package com.kokannadian.companion.app.chat

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.kokannadian.companion.actions.permissions.PermissionStatusHelper
import com.kokannadian.companion.actions.permissions.isSatisfied
import com.kokannadian.companion.core.permissions.CompanionPermission

/**
 * How the chat screen obtains an Android permission named by ToolResult.needsPermission.
 * Pure mapping (unit-tested); the Compose side launches the matching activity-result contract.
 */
sealed interface PermissionRoute {
    /** Already granted or not needed on this API level: just retry the tool. */
    data object AlreadyGranted : PermissionRoute

    /** Normal runtime permission dialog. */
    data class Runtime(
        val permissions: List<String>,
    ) : PermissionRoute

    /** SCHEDULE_EXACT_ALARM (API 31+) is a special app-op: open the system settings page. */
    data object ExactAlarmSettings : PermissionRoute

    /** Notifications switched off in Settings (any API level): open this app's notification settings. */
    data object NotificationSettings : PermissionRoute

    /** Only the Reminders channel is switched off: open that channel's settings (then app notifications, app details). */
    data object ChannelNotificationSettings : PermissionRoute

    companion object {
        fun forPermission(
            permission: String,
            sdkInt: Int,
            isGranted: (String) -> Boolean,
            canScheduleExact: () -> Boolean,
            notificationsOn: () -> Boolean,
        ): PermissionRoute =
            when (permission) {
                CompanionPermission.NOTIFICATION_SETTINGS -> if (notificationsOn()) AlreadyGranted else NotificationSettings
                CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS -> if (notificationsOn()) AlreadyGranted else ChannelNotificationSettings
                Manifest.permission.SCHEDULE_EXACT_ALARM, "android.permission.USE_EXACT_ALARM" ->
                    if (sdkInt < Build.VERSION_CODES.S || canScheduleExact()) AlreadyGranted else ExactAlarmSettings
                Manifest.permission.POST_NOTIFICATIONS ->
                    if (sdkInt < Build.VERSION_CODES.TIRAMISU || isGranted(permission)) AlreadyGranted else Runtime(listOf(permission))
                Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR -> {
                    val both = listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                    if (both.all(isGranted)) AlreadyGranted else Runtime(both)
                }
                else -> if (isGranted(permission)) AlreadyGranted else Runtime(listOf(permission))
            }

        fun forPermission(
            context: Context,
            permission: String,
        ): PermissionRoute =
            forPermission(
                permission,
                Build.VERSION.SDK_INT,
                isGranted = { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED },
                canScheduleExact = { canScheduleExactAlarms(context) },
                notificationsOn = { notificationsOn(context) },
            )
    }
}

fun canScheduleExactAlarms(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

/** The app's notification switch and its Reminders channel are both on (what set_reminder checks). */
fun notificationsOn(context: Context): Boolean = PermissionStatusHelper.from(context).notifications().isSatisfied

/** This app's notification settings (API 26+, minSdk): the app switch and its channels. */
fun appNotificationSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

/** The Reminders channel's own settings page (API 26+). */
fun remindersChannelSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, CompanionPermission.REMINDERS_CHANNEL_ID)

/** This app's details page: the last fallback when a notification settings screen doesn't exist on the device. */
fun appDetailsSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())

/** What the card's Open settings button tries, in order, for [route]; empty for routes that don't open notification settings. */
fun notificationSettingsIntents(
    context: Context,
    route: PermissionRoute,
): List<Intent> =
    when (route) {
        PermissionRoute.NotificationSettings -> listOf(appNotificationSettingsIntent(context), appDetailsSettingsIntent(context))
        PermissionRoute.ChannelNotificationSettings ->
            listOf(
                remindersChannelSettingsIntent(context),
                appNotificationSettingsIntent(context),
                appDetailsSettingsIntent(context),
            )
        else -> emptyList()
    }

/**
 * Launches the first of [intents] that the device can open (ActivityNotFoundException or SecurityException moves on
 * to the next, like ActivityPermissionRequester). Returns false if none could be opened.
 */
fun launchFirst(
    intents: List<Intent>,
    launch: (Intent) -> Unit,
): Boolean =
    intents.any { intent ->
        try {
            launch(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

/**
 * The chat card's Open settings for a notification route: launches the first screen that opens; if none does, calls
 * [onNothingOpened] once (the chat says SETTINGS_COULDNT_OPEN, or SETTINGS_COULDNT_OPEN_NOTIFICATIONS for the app's
 * notifications page; error `settings_unavailable`, and nothing retries).
 */
fun openNotificationSettings(
    intents: List<Intent>,
    launch: (Intent) -> Unit,
    onNothingOpened: () -> Unit,
) {
    if (!launchFirst(intents, launch)) onNothingOpened()
}

/**
 * The exact-alarm screens the chat card's Open settings tries, in order, like ActivityPermissionRequester's chain:
 * the Alarms & reminders special access page for this app (API 31+), then app details. Below 31 only app details (the
 * route is only used on 31+).
 */
fun exactAlarmSettingsIntents(context: Context): List<Intent> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
            appDetailsSettingsIntent(context),
        )
    } else {
        listOf(appDetailsSettingsIntent(context))
    }

/** The first exact-alarm screen ([exactAlarmSettingsIntents]); the card itself uses [openExactAlarmSettings]. */
fun exactAlarmSettingsIntent(context: Context): Intent = exactAlarmSettingsIntents(context).first()

/**
 * The chat card's Open settings for exact alarms (card-only path): launches the first of [intents] that opens
 * ([launchFirst]: ActivityNotFoundException or SecurityException moves on). If none does, calls [onNothingOpened] once;
 * the card reports "not allowed", the same DENIED the real requester returns, so set_reminder (exact alarms are optional)
 * is re-dispatched once and set inexact with its "may be up to about an hour late, or later while the phone is asleep" note. Never settings_unavailable.
 */
fun openExactAlarmSettings(
    intents: List<Intent>,
    launch: (Intent) -> Unit,
    onNothingOpened: () -> Unit,
) {
    if (!launchFirst(intents, launch)) onNothingOpened()
}
