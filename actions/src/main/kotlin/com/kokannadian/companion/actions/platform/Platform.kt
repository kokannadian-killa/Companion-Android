package com.kokannadian.companion.actions.platform

import com.kokannadian.companion.core.permissions.CompanionPermission

/**
 * What the tools need from Android, behind small interfaces so the tools are plain-JVM unit-testable.
 * Real implementations: [AndroidDevicePermissions], [AndroidIntentLauncher], [AndroidAppCatalog].
 */
interface DevicePermissions {
    /** Build.VERSION.SDK_INT */
    val sdkInt: Int

    /** POST_NOTIFICATIONS granted (always true below API 33). */
    fun canPostNotifications(): Boolean

    /** The user hasn't turned notifications off for the app in Settings (any API level). */
    fun notificationsEnabled(): Boolean

    /** AlarmManager.canScheduleExactAlarms() (always true below API 31). */
    fun canScheduleExactAlarms(): Boolean

    /**
     * The "Reminders" notification channel isn't blocked in Settings (channels exist from API 26, so this applies at every
     * supported level). A channel that hasn't been created yet counts as enabled: it is created at high importance.
     */
    fun reminderChannelEnabled(): Boolean = true
}

/**
 * A platform-neutral description of an activity Intent (no android.content.Intent, so tests can assert on it).
 * [extras] values must be String, Int, Long or Boolean.
 */
data class IntentSpec(
    val action: String,
    val data: String? = null,
    val type: String? = null,
    val extras: Map<String, Any> = emptyMap(),
)

enum class LaunchOutcome { LAUNCHED, NO_HANDLER, FAILED }

interface IntentLauncher {
    /** Starts the activity (NEW_TASK, from the application context). Never throws. */
    fun launch(spec: IntentSpec): LaunchOutcome
}

data class AppEntry(
    val label: String,
    val packageName: String,
)

interface AppCatalog {
    /** Launcher-visible apps (needs the MAIN/LAUNCHER <queries> entry on API 30+). */
    fun launchableApps(): List<AppEntry>

    /** Starts the app's launch intent. Never throws. */
    fun launch(packageName: String): LaunchOutcome

    /**
     * Whether [packageName] is installed with a launcher entry (getLaunchIntentForPackage, visible through the
     * MAIN/LAUNCHER `<queries>` entry; no QUERY_ALL_PACKAGES). Never throws.
     */
    fun isInstalled(packageName: String): Boolean = launchableApps().any { it.packageName == packageName }
}

/**
 * Remembers whether we've already sent the user to the exact-alarm settings screen, and the last exact-alarm
 * access we saw (so a revoke that happened while we weren't running is noticed on the next start).
 */
interface ExactAlarmPromptMemory {
    fun alreadyAsked(): Boolean

    fun markAsked()

    /**
     * Forget [markAsked]; called whenever access is seen granted, so a later revoke prompts again
     * (TEST_APK steps 49–52 and 56).
     */
    fun reset()

    /** null = never recorded. */
    fun lastKnownExact(): Boolean?

    fun setLastKnownExact(exact: Boolean)
}

object AndroidPermissionNames {
    const val POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"
    const val SCHEDULE_EXACT_ALARM = "android.permission.SCHEDULE_EXACT_ALARM"

    /** Not a permission: "open this app's notification settings" (one definition: CompanionPermission). */
    const val APP_NOTIFICATION_SETTINGS = CompanionPermission.NOTIFICATION_SETTINGS

    /** Not a permission: "open the Reminders channel's settings" (one definition: CompanionPermission). */
    const val CHANNEL_NOTIFICATION_SETTINGS = CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS
    const val API_S = 31 // Android 12: exact-alarm special access
    const val API_TIRAMISU = 33 // Android 13: runtime notification permission
}
