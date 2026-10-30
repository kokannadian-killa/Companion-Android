package com.kokannadian.companion.app.chat

import android.Manifest
import android.app.AlarmManager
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

    companion object {
        fun forPermission(
            permission: String,
            sdkInt: Int,
            isGranted: (String) -> Boolean,
            canScheduleExact: () -> Boolean,
            notificationsOn: () -> Boolean = { true },
        ): PermissionRoute =
            when (permission) {
                CompanionPermission.NOTIFICATION_SETTINGS -> if (notificationsOn()) AlreadyGranted else NotificationSettings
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

/** Exact-alarm special access page (API 31+); app details as a fallback (the route is only used on 31+). */
fun exactAlarmSettingsIntent(context: Context): Intent {
    val pkg = "package:${context.packageName}".toUri()
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
    }
}
