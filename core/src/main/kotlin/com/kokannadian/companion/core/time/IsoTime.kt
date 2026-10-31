package com.kokannadian.companion.core.time

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * The one ISO-8601 parser for tool times, shared by :actions ([com.kokannadian.companion.actions.reminders.ReminderTime]
 * `parseIso` delegates here) and Maya's lines in :chat, so a time the tool accepts is never shown as "the time you asked".
 */
object IsoTime {
    /**
     * Parses ISO-8601: local (`2026-10-25T14:30`, `2026-10-25T14:30:05`, interpreted in [zone]), offset
     * (`2026-10-25T14:30:00-06:00`, `...Z`) or zoned (`2026-10-25T14:30-06:00[America/Edmonton]`).
     * A space instead of `T` is tolerated. Returns null if unparseable.
     */
    fun parse(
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

    /** [parse], as the wall-clock time in [zone] (what the user sees on their phone). */
    fun parseLocal(
        text: String,
        zone: ZoneId,
    ): LocalDateTime? = parse(text, zone)?.atZone(zone)?.toLocalDateTime()
}
