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

        /** Maps an Android permission name (e.g. from ToolResult.needsPermission) back to its group, or null. */
        fun fromAndroidName(name: String): CompanionPermission? =
            if (name == NOTIFICATION_SETTINGS) NOTIFICATIONS else entries.firstOrNull { name in it.androidNames }
    }
}

enum class PermissionStatus {
    GRANTED,
    DENIED,

    /** Not needed on this Android version (e.g. POST_NOTIFICATIONS below API 33). */
    NOT_REQUIRED,

    /** Not checked yet, or no real requester is wired in. */
    UNKNOWN,
}

/**
 * Checks and requests permissions. Implemented by :actions (activity-result launchers,
 * the exact-alarm settings intent, and so on); onboarding and chat only call this interface.
 */
interface PermissionRequester {
    fun status(permission: CompanionPermission): PermissionStatus

    suspend fun request(permission: CompanionPermission): PermissionStatus
}
