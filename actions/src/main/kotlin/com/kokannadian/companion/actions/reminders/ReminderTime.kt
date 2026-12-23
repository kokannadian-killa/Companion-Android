package com.kokannadian.companion.actions.reminders

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Pure time helpers (no Android deps) so they are plain-JVM testable. */
object ReminderTime {
    const val MAX_IN_MINUTES = 525_600 // one year

    /**
     * Parses an ISO-8601 time. Accepts offset (`2026-10-25T14:30:00-06:00`, `...Z`), zoned
     * (`2026-10-25T14:30-06:00[America/Edmonton]`) or local (`2026-10-25T14:30`, interpreted in [zone]).
     * Returns null if unparseable.
     */
    fun parseIso(text: String, zone: ZoneId): Instant? {
        val t = text.trim().let { if (it.length > 10 && it[10] == ' ') it.replaceRange(10, 11, "T") else it }
        try { return ZonedDateTime.parse(t, DateTimeFormatter.ISO_ZONED_DATE_TIME).toInstant() } catch (_: DateTimeParseException) {}
        try { return OffsetDateTime.parse(t).toInstant() } catch (_: DateTimeParseException) {}
        try { return LocalDateTime.parse(t).atZone(zone).toInstant() } catch (_: DateTimeParseException) {}
        return null
    }

    fun inMinutes(now: Instant, minutes: Int): Instant = now.plus(Duration.ofMinutes(minutes.toLong()))

    /**
     * Next occurrence strictly after [now] for a repeating reminder whose last trigger was [last].
     * Uses wall-clock arithmetic in [zone] so a daily 8:00 stays 8:00 across DST. Null for [Repeat.NONE].
     */
    fun nextOccurrence(last: Instant, repeat: Repeat, now: Instant, zone: ZoneId): Instant? {
        if (repeat == Repeat.NONE) return null
        var t = last.atZone(zone)
        var guard = 0
        do {
            t = when (repeat) {
                Repeat.DAILY -> t.plusDays(1)
                Repeat.WEEKLY -> t.plusWeeks(1)
                Repeat.NONE -> return null
            }
            guard++
        } while (!t.toInstant().isAfter(now) && guard < 10_000)
        return t.toInstant()
    }

    /** e.g. "2:30 PM today", "8:00 AM tomorrow", "9:15 AM on Thu, Oct 29". */
    fun describe(at: Instant, now: Instant, zone: ZoneId, locale: Locale = Locale.getDefault()): String {
        val z = at.atZone(zone)
        val time = DateTimeFormatter.ofPattern("h:mm a", locale).format(z)
        val today = now.atZone(zone).toLocalDate()
        val day: LocalDate = z.toLocalDate()
        return when (day) {
            today -> "$time today"
            today.plusDays(1) -> "$time tomorrow"
            else -> "$time on " + DateTimeFormatter.ofPattern(if (day.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy", locale).format(z)
        }
    }

    fun describeRepeat(repeat: Repeat): String = when (repeat) {
        Repeat.NONE -> ""
        Repeat.DAILY -> ", every day"
        Repeat.WEEKLY -> ", every week"
    }
}
