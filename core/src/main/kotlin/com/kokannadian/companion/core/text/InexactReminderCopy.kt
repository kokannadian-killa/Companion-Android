package com.kokannadian.companion.core.text

/**
 * Shared inexact-reminder delay honesty for Settings ([app] PermissionCopy), the set_reminder tool message
 * ([actions]), and Maya's chat caveat ([chat] PersonaLines). One sentence so users hear the same thing everywhere.
 *
 * Matches AlarmReminderScheduler's note: up to about an hour late on Android 12+, and later while the phone is asleep
 * (Doze). Plain words — no "Doze" jargon in the user-facing string.
 */
object InexactReminderCopy {
    const val DELAY = "may be up to about an hour late, or later while the phone is asleep"
}
