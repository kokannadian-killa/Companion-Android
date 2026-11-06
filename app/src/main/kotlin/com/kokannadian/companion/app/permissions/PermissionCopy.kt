package com.kokannadian.companion.app.permissions

/**
 * User-facing text for the permission steps and the Permissions settings section. `{app}` is replaced with
 * @string/app_name at render time ([fill]); the app name is never hardcoded (the store name isn't final).
 * Placeholder English like the rest of onboarding; move to strings.xml when localization starts.
 */
object PermissionCopy {
    const val APP_TOKEN = "{app}"

    fun fill(
        text: String,
        appName: String,
    ): String = text.replace(APP_TOKEN, appName)

    // ---- notifications step (API 33+) ----
    // Only reminders use this app's notifications (AndroidReminderNotifier); start_timer and set_alarm hand off to the
    // clock app (AlarmClock intents), which shows its own alerts. Don't promise timer notifications here.
    const val NOTIF_TITLE = "Can I send you notifications?"
    const val NOTIF_BODY =
        "That's how your reminders reach you, even when {app} is closed. " +
            "Timers and alarms ring in your clock app, not here. I only notify you about things you asked for."
    const val NOTIF_ALLOW = "Allow notifications"
    const val NOTIF_OPEN_SETTINGS = "Open settings"
    const val NOTIF_BLOCKED_HINT =
        "Notifications are blocked for {app}. Tap Open settings, turn them on, then come back."

    /** Only the Reminders channel is switched off (the app's notifications are on). */
    const val NOTIF_CHANNEL_BLOCKED_HINT =
        "Reminder notifications are switched off for {app}. Tap Open settings, turn on Reminders, then come back."
    const val NOTIF_GRANTED = "Notifications are on ✓"
    const val NOTIF_SKIP_NOTE = "If you skip this, reminders can't pop up. You can turn notifications on later in {app}'s settings."

    // ---- exact alarms step (API 31+) ----
    const val EXACT_TITLE = "Let reminders fire on time"
    const val EXACT_BODY =
        "Android needs your OK for {app} to set alarms & reminders, so reminders fire on time. " +
            "On the next screen, turn on \"Allow setting alarms and reminders\", then come back."
    const val EXACT_OPEN = "Open settings"
    const val EXACT_GRANTED = "Alarms & reminders allowed ✓"

    /**
     * Shared inexact-delay caveat (exact alarms off). Matches [com.kokannadian.companion.actions.reminders.AlarmReminderScheduler]'s
     * honesty: up to about an hour late on Android 12+, and later while the phone is asleep (Doze). Plain words, no jargon.
     */
    const val INEXACT_DELAY = "may be up to about an hour late, or later while the phone is asleep"

    const val EXACT_SKIP_NOTE = "If you skip this, reminders still work, but they $INEXACT_DELAY."

    // ---- settings section ----
    const val SECTION_TITLE = "Permissions"
    const val SECTION_BODY = "Reminders need these to reach you on time. You can change them any time."
    const val ROW_NOTIFICATIONS = "Notifications"
    const val ROW_EXACT = "Alarms & reminders"
    const val STATE_ON = "On"
    const val STATE_NOT_NEEDED = "Not needed on this Android version"
    const val STATE_NOTIF_OFF = "Off: reminders can't pop up"
    const val STATE_EXACT_OFF = "Off: reminders $INEXACT_DELAY"
    const val STATE_UNKNOWN = "Not checked yet"
    const val BUTTON_TURN_ON = "Turn on"

    // ---- calendar (no permission: add_calendar_event opens the calendar app's own insert screen) ----
    const val ROW_CALENDAR = "Calendar"
    const val CALENDAR_WHY = "So I can open your calendar with the event filled in for you to save"
}
