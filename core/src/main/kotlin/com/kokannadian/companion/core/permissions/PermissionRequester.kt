package com.kokannadian.companion.core.permissions

/**
 * Permissions the app explains during onboarding and asks for before a tool needs them.
 * [androidNames] are the runtime/special permissions behind each one (matches ToolResult.needsPermission values).
 */
enum class CompanionPermission(
    val androidNames: List<String>,
) {
    NOTIFICATIONS(listOf("android.permission.POST_NOTIFICATIONS")),
    EXACT_ALARMS(listOf("android.permission.SCHEDULE_EXACT_ALARM")),
    CALENDAR(listOf("android.permission.READ_CALENDAR", "android.permission.WRITE_CALENDAR")),
    ;

    companion object {
        /**
         * Not a permission: the Settings action a tool names in ToolResult.needsPermission when the app's notifications
         * (or its Reminders channel) are switched off in Settings. No dialog can fix that, so the chat card's button opens
         * ACTION_APP_NOTIFICATION_SETTINGS for this app instead, then the call is retried once. Requests no manifest permission.
         */
        const val NOTIFICATION_SETTINGS = "android.settings.APP_NOTIFICATION_SETTINGS"

        /**
         * Not a permission: like [NOTIFICATION_SETTINGS], but only the Reminders channel ([REMINDERS_CHANNEL_ID]) is
         * switched off while the app's notifications are on. The card opens ACTION_CHANNEL_NOTIFICATION_SETTINGS for that
         * channel (falling back to the app's notification settings, then app details). Requests no manifest permission.
         */
        const val CHANNEL_NOTIFICATION_SETTINGS = "android.settings.CHANNEL_NOTIFICATION_SETTINGS"

        /** The notification channel reminders post to (AndroidReminderNotifier.CHANNEL_ID). */
        const val REMINDERS_CHANNEL_ID = "reminders"

        /** Error key when no Settings screen could be opened at all ([PermissionStatus.SETTINGS_UNAVAILABLE]). */
        const val SETTINGS_UNAVAILABLE_ERROR = "settings_unavailable"

        /** True for either "open notification settings" value above (the card's button reads "Open settings"). */
        fun isNotificationSettings(name: String): Boolean = name == NOTIFICATION_SETTINGS || name == CHANNEL_NOTIFICATION_SETTINGS

        /** Maps an Android permission name (e.g. from ToolResult.needsPermission) back to its group, or null. */
        fun fromAndroidName(name: String): CompanionPermission? =
            if (isNotificationSettings(name)) NOTIFICATIONS else entries.firstOrNull { name in it.androidNames }
    }
}

/**
 * Every card value (ToolResult.needsPermission) that can end in "no Settings screen opened"
 * ([PermissionStatus.SETTINGS_UNAVAILABLE]), grouped by the line Maya says. ChatController maps these with an exhaustive
 * `when`, so a new route doesn't compile until it has a line. Only [CHANNEL_NOTIFICATION_SETTINGS] says Reminders. A card
 * value that isn't listed here gets the generic line too (a guarded default), but every [CompanionPermission] name is
 * listed (pinned in ChatControllerTest).
 */
enum class SettingsRoute(
    vararg cardValues: String,
) {
    /** The app's notification settings ([CompanionPermission.NOTIFICATION_SETTINGS]). */
    APP_NOTIFICATION_SETTINGS(CompanionPermission.NOTIFICATION_SETTINGS),

    /** The Reminders channel's settings ([CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS]). */
    CHANNEL_NOTIFICATION_SETTINGS(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS),

    /**
     * POST_NOTIFICATIONS permanently denied: the system dialog won't show again, so the requester opens the app's
     * notification settings instead (NotificationAsk.OPEN_SETTINGS).
     */
    POST_NOTIFICATIONS_DENIED("android.permission.POST_NOTIFICATIONS"),

    /** Exact alarms ([CompanionPermission.EXACT_ALARMS] and USE_EXACT_ALARM), if a requester reports SETTINGS_UNAVAILABLE. */
    EXACT_ALARMS("android.permission.SCHEDULE_EXACT_ALARM", "android.permission.USE_EXACT_ALARM"),

    /** Calendar ([CompanionPermission.CALENDAR]), if a requester reports SETTINGS_UNAVAILABLE. */
    CALENDAR("android.permission.READ_CALENDAR", "android.permission.WRITE_CALENDAR"),
    ;

    /** The card values this route covers. */
    val cardValues: List<String> = cardValues.toList()

    companion object {
        /** The route for a card's permission value (ToolResult.needsPermission), or null if it isn't listed. */
        fun of(name: String): SettingsRoute? = entries.firstOrNull { name in it.cardValues }
    }
}

enum class PermissionStatus {
    GRANTED,
    DENIED,

    /** Not needed on this Android version (e.g. POST_NOTIFICATIONS below API 33). */
    NOT_REQUIRED,

    /** Not checked yet, or no real requester is wired in. */
    UNKNOWN,

    /**
     * The request had to open a Settings screen and none opened on this device (every fallback threw). Not a "no":
     * the chat says so (error [CompanionPermission.SETTINGS_UNAVAILABLE_ERROR]) and does not wait to retry.
     */
    SETTINGS_UNAVAILABLE,
}

/**
 * Checks and requests permissions. Implemented by :actions (activity-result launchers,
 * the exact-alarm settings intent, and so on); onboarding and chat only call this interface.
 */
interface PermissionRequester {
    fun status(permission: CompanionPermission): PermissionStatus

    suspend fun request(permission: CompanionPermission): PermissionStatus
}
