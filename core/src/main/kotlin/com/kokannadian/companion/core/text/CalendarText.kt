package com.kokannadian.companion.core.text

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The one wording for add_calendar_event, shared by its approval-card summary and result line (:actions) and Maya's
 * card prompt (:chat), so all three say the same thing. The tool only opens the calendar app's "new event" screen
 * pre-filled; nothing is saved until the user taps Save there, so the copy says "open … filled in", never "add".
 *
 * Title, time and location are each optional and read naturally in any combination:
 * - `your calendar with "Dentist" filled in for 3:00 PM tomorrow at Riverside Clinic`
 * - `your calendar with "Dentist" filled in for 3:00 PM tomorrow`
 * - `your calendar with "Dentist" filled in at Riverside Clinic`
 * - `your calendar with a new event filled in`
 *
 * Title and location are made single-line and capped at [MAX_PART] characters (with "…"), like other card text.
 */
object CalendarText {
    const val MAX_PART = 60

    /** Allow only opens the calendar with the event filled in; the user saves it there (matches [result]'s "Tap Save"). */
    const val PROMPT_END = "Tap Allow, then tap Save there to keep it."

    /** Approval card summary: `open your calendar with "Dentist" filled in for 3:00 PM tomorrow`. */
    fun summary(
        title: String?,
        whenText: String?,
        location: String?,
    ): String = "open " + details(title, whenText, location)

    /** Maya's Allow/Deny prompt: `Want me to open your calendar with … filled in …? Tap Allow, then tap Save there to keep it.` */
    fun prompt(
        title: String?,
        whenText: String?,
        location: String?,
    ): String = "Want me to open ${details(title, whenText, location)}? $PROMPT_END"

    /** The tool's result once the calendar app opened: `Opened your calendar with … filled in …. Tap Save to keep it.` */
    fun result(
        title: String?,
        whenText: String?,
        location: String?,
    ): String = "Opened ${details(title, whenText, location)}. Tap Save to keep it."

    /** The shared middle: `your calendar with "Dentist" filled in for 3:00 PM tomorrow at Riverside Clinic`. */
    fun details(
        title: String?,
        whenText: String?,
        location: String?,
    ): String =
        buildString {
            append("your calendar with ")
            append(clean(title, MAX_PART)?.let { "\"$it\"" } ?: "a new event")
            append(" filled in")
            clean(whenText, Int.MAX_VALUE)?.let { append(" for ").append(it) }
            clean(location, MAX_PART)?.let { append(" at ").append(it) }
        }

    /** The event's start in words: "3:00 PM today", "9:00 AM tomorrow", "3:00 PM on Fri, Oct 30" (", 2027" another year). */
    fun describeWhen(
        start: LocalDateTime,
        today: LocalDate,
        locale: Locale = Locale.US,
    ): String {
        val time = start.format(DateTimeFormatter.ofPattern("h:mm a", locale))
        val day = start.toLocalDate()
        return when (day) {
            today -> "$time today"
            today.plusDays(1) -> "$time tomorrow"
            else ->
                "$time on " +
                    day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy", locale))
        }
    }

    private fun clean(
        s: String?,
        max: Int,
    ): String? {
        val one = s?.replace(Regex("\\s+"), " ")?.trim()
        if (one.isNullOrEmpty()) return null
        return if (one.length > max) one.take(max - 1).trimEnd() + "…" else one
    }
}
