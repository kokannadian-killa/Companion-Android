package com.kokannadian.companion.actions.reminders

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.TextStyle
import java.util.Locale

/** Pure time helpers (no Android deps), plain-JVM testable. */
object ReminderTime {
    const val MAX_IN_MINUTES = 525_600 // one year

    /**
     * Parses ISO-8601: local (`2026-10-25T14:30`, `2026-10-25T14:30:05`, interpreted in [zone]), offset
     * (`2026-10-25T14:30:00-06:00`, `...Z`) or zoned (`2026-10-25T14:30-06:00[America/Edmonton]`).
     * A space instead of `T` is tolerated. Returns null if unparseable.
     */
    fun parseIso(
        text: String,
        zone: ZoneId,
    ): Instant? {
        val t = text.trim().let { if (it.length > 10 && it[10] == ' ') it.replaceRange(10, 11, "T") else it }
        try {
            return LocalDateTime.parse(t).atZone(zone).toInstant()
        } catch (_: DateTimeParseException) {
        }
        try {
            return OffsetDateTime.parse(t).toInstant()
        } catch (_: DateTimeParseException) {
        }
        try {
            return ZonedDateTime.parse(t, DateTimeFormatter.ISO_ZONED_DATE_TIME).toInstant()
        } catch (_: DateTimeParseException) {
        }
        return null
    }

    fun inMinutes(
        now: Instant,
        minutes: Long,
    ): Instant = now.plus(Duration.ofMinutes(minutes))

    /**
     * Next occurrence strictly after [now] of a series whose occurrence is at [last] (its local time is the series'
     * time); wall-clock arithmetic in [zone] so a daily 8:00 stays 8:00 across DST. See [Recurrence].
     */
    fun nextOccurrence(
        last: Instant,
        repeat: Repeat,
        now: Instant,
        zone: ZoneId,
    ): Instant? {
        val local = last.atZone(zone).toLocalDateTime()
        return Recurrence.advance(local.toLocalDate(), 1, repeat.copy(until = null, count = null), local, zone, now)?.at
    }

    /** e.g. "2:30 PM today", "8:00 AM tomorrow", "9:15 AM on Thu, Oct 29". */
    fun describe(
        at: Instant,
        now: Instant,
        zone: ZoneId,
        locale: Locale = Locale.US,
    ): String {
        val z = at.atZone(zone)
        val time = DateTimeFormatter.ofPattern("h:mm a", locale).format(z)
        val today = now.atZone(zone).toLocalDate()
        val day: LocalDate = z.toLocalDate()
        return when (day) {
            today -> "$time today"
            today.plusDays(1) -> "$time tomorrow"
            else ->
                "$time on " +
                    DateTimeFormatter.ofPattern(if (day.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy", locale).format(z)
        }
    }

    /** ", every day", ", every weekday", ... or "" for a one-time reminder. */
    fun describeRepeat(
        repeat: Repeat,
        anchor: LocalDateTime? = null,
    ): String = repeatLabel(repeat, anchor).let { if (it.isEmpty()) "" else ", $it" }

    /**
     * "every day", "every weekday", "every week on Mon, Wed", "every month on the 31st (or the last day)", with
     * " until Dec 31, 2026" / " 5 times in all"; "" for a one-time reminder. [anchor] = the series' first local
     * date-time (weekday of a plain weekly, day of a monthly).
     */
    fun repeatLabel(
        repeat: Repeat,
        anchor: LocalDateTime? = null,
        locale: Locale = Locale.US,
    ): String {
        val f = repeat.freq ?: return ""
        val dayName = { d: DayOfWeek -> d.getDisplayName(TextStyle.SHORT, locale) }
        val base =
            when (f) {
                Freq.DAILY -> "every day"
                Freq.WEEKDAYS -> "every weekday"
                Freq.WEEKLY -> {
                    val days = repeat.days.ifEmpty { anchor?.let { setOf(it.dayOfWeek) } ?: emptySet() }
                    if (days.isEmpty()) {
                        "every week"
                    } else {
                        "every week on " +
                            Repeat.DAY_ORDER.filter { it in days }.joinToString(", ") { dayName(it) }
                    }
                }
                Freq.MONTHLY -> {
                    val d = anchor?.dayOfMonth
                    when {
                        d == null -> "every month"
                        d > 28 -> "every month on the ${ordinal(d)} (or the last day)"
                        else -> "every month on the ${ordinal(d)}"
                    }
                }
            }
        val until = repeat.until?.let { " until " + DateTimeFormatter.ofPattern("MMM d, yyyy", locale).format(it) } ?: ""
        val count = repeat.count?.let { if (it == 1) ", once" else ", $it times in all" } ?: ""
        return base + until + count
    }

    private fun ordinal(n: Int): String =
        n.toString() +
            when {
                n % 100 in 11..13 -> "th"
                n % 10 == 1 -> "st"
                n % 10 == 2 -> "nd"
                n % 10 == 3 -> "rd"
                else -> "th"
            }
}
