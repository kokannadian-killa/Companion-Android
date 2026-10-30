package com.kokannadian.companion.actions.permissions

import android.content.Context
import com.kokannadian.companion.actions.platform.AndroidDevicePermissions
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.platform.DevicePermissions
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus

/** GRANTED or NOT_REQUIRED: nothing for the user to do. */
val PermissionStatus.isSatisfied: Boolean get() = this == PermissionStatus.GRANTED || this == PermissionStatus.NOT_REQUIRED

/** The state of the two permissions reminders depend on, at one moment. */
data class PermissionSnapshot(
    val notifications: PermissionStatus,
    val exactAlarms: PermissionStatus,
) {
    val allSatisfied: Boolean get() = notifications.isSatisfied && exactAlarms.isSatisfied
}

/** What asking for notifications should do right now (TEST_APK steps 6–7, 12 and 65). */
enum class NotificationAsk {
    /** API 32 and below with notifications on: no runtime permission exists. */
    NOT_REQUIRED,

    ALREADY_GRANTED,

    /** Show the system POST_NOTIFICATIONS dialog. */
    SHOW_PROMPT,

    /**
     * The dialog would never appear (denied twice / "don't ask again"), or notifications are switched off in Settings:
     * send the user to ACTION_APP_NOTIFICATION_SETTINGS instead.
     */
    OPEN_SETTINGS,
}

/**
 * Pure rules (no Android calls) so they're unit-testable per API level.
 * Notifications: runtime permission on API 33+ (TIRAMISU). Exact alarms: special access on API 31+ (S).
 */
object PermissionRules {
    fun hasNotificationStep(sdkInt: Int): Boolean = sdkInt >= AndroidPermissionNames.API_TIRAMISU

    fun hasExactAlarmStep(sdkInt: Int): Boolean = sdkInt >= AndroidPermissionNames.API_S

    /**
     * Below 33 there's no permission to ask for, but the user can still switch notifications off in Settings, which
     * reads as DENIED (fixable only in Settings).
     */
    fun notifications(
        sdkInt: Int,
        runtimeGranted: Boolean,
        enabledInSettings: Boolean,
    ): PermissionStatus =
        when {
            !enabledInSettings -> PermissionStatus.DENIED
            !hasNotificationStep(sdkInt) -> PermissionStatus.NOT_REQUIRED
            runtimeGranted -> PermissionStatus.GRANTED
            else -> PermissionStatus.DENIED
        }

    fun exactAlarms(
        sdkInt: Int,
        canScheduleExact: Boolean,
    ): PermissionStatus =
        when {
            !hasExactAlarmStep(sdkInt) -> PermissionStatus.NOT_REQUIRED
            canScheduleExact -> PermissionStatus.GRANTED
            else -> PermissionStatus.DENIED
        }

    /**
     * @param askedBefore we have launched the system dialog at least once (persisted by the caller).
     * @param showRationale Activity.shouldShowRequestPermissionRationale(POST_NOTIFICATIONS): true after one denial,
     *   false again once the user denied twice ("don't ask again"), and false before the first ask.
     */
    fun notificationAsk(
        sdkInt: Int,
        runtimeGranted: Boolean,
        enabledInSettings: Boolean,
        askedBefore: Boolean,
        showRationale: Boolean,
    ): NotificationAsk =
        when {
            !hasNotificationStep(sdkInt) -> if (enabledInSettings) NotificationAsk.NOT_REQUIRED else NotificationAsk.OPEN_SETTINGS
            runtimeGranted && enabledInSettings -> NotificationAsk.ALREADY_GRANTED
            runtimeGranted -> NotificationAsk.OPEN_SETTINGS // granted, but the app's notifications are switched off
            askedBefore && !showRationale -> NotificationAsk.OPEN_SETTINGS // permanently denied
            else -> NotificationAsk.SHOW_PROMPT
        }
}

/**
 * Reports the current state of the notification and exact-alarm permissions. Cheap; call it on every resume.
 * ```
 * val status = PermissionStatusHelper.from(context)
 * if (!status.exactAlarms().isSatisfied) { ... }
 * ```
 */
class PermissionStatusHelper(
    private val device: DevicePermissions,
) {
    val sdkInt: Int get() = device.sdkInt

    /** Off in Settings counts the app's switch and its Reminders channel (the one our notifications post to). */
    fun notifications(): PermissionStatus = PermissionRules.notifications(device.sdkInt, device.canPostNotifications(), enabledInSettings())

    private fun enabledInSettings(): Boolean = device.notificationsEnabled() && device.reminderChannelEnabled()

    /** The app's notifications are on but its Reminders channel is switched off (open that channel's settings). */
    fun remindersChannelOnlyOff(): Boolean = device.notificationsEnabled() && !device.reminderChannelEnabled()

    fun exactAlarms(): PermissionStatus = PermissionRules.exactAlarms(device.sdkInt, device.canScheduleExactAlarms())

    fun snapshot(): PermissionSnapshot = PermissionSnapshot(notifications(), exactAlarms())

    /** CALENDAR isn't tracked here (add_calendar_event uses the Calendar app's own screen): UNKNOWN. */
    fun status(permission: CompanionPermission): PermissionStatus =
        when (permission) {
            CompanionPermission.NOTIFICATIONS -> notifications()
            CompanionPermission.EXACT_ALARMS -> exactAlarms()
            CompanionPermission.CALENDAR -> PermissionStatus.UNKNOWN
        }

    fun notificationAsk(
        askedBefore: Boolean,
        showRationale: Boolean,
    ): NotificationAsk =
        PermissionRules.notificationAsk(
            device.sdkInt,
            device.canPostNotifications(),
            enabledInSettings(),
            askedBefore,
            showRationale,
        )

    companion object {
        fun from(context: Context): PermissionStatusHelper = PermissionStatusHelper(AndroidDevicePermissions(context))
    }
}
