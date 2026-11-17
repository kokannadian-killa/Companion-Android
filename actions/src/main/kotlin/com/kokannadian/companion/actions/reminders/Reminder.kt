package com.kokannadian.companion.actions.reminders

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class Reminder(
    val id: String,
    val text: String,
    /** The next occurrence (one-time: the only one). */
    val triggerAtMillis: Long,
    val repeat: Repeat = Repeat.NONE,
    val createdAtMillis: Long,
    /**
     * Repeating reminders: the zone whose wall-clock time they keep ("daily at 8 AM"). On a time-zone change they are
     * moved to the same local time in the new zone ([ReminderEngine.rescheduleAll]). One-shots keep their absolute
     * instant and ignore this. null = legacy / not recorded (treated as the current zone).
     */
    val zoneId: String? = null,
    /**
     * The last time it came due, the notification couldn't be shown (notifications off / permission revoked).
     * Kept, not deleted: it's retried on the next app start, boot or permission change, and list_reminders reports it.
     */
    val missed: Boolean = false,
    /**
     * Repeating: the series' first local date-time. Its time of day is every occurrence's time, its date the day of
     * month (monthly) and the weekday (weekly without `days`). null (legacy) = the trigger's local time in [zoneId].
     */
    val anchor: LocalDateTime? = null,
    /** Repeating: 1-based number of the occurrence at [triggerAtMillis] (for `count`). */
    val occurrence: Int = 1,
    /** A Snooze tap on a repeating reminder: one extra showing at this time; the series itself is unchanged. */
    val snoozeAtMillis: Long? = null,
    /**
     * True when the model wrote it (set_reminder / edit_reminder with [com.kokannadian.companion.core.tools.CallOrigin.MODEL]).
     * Snooze and the next occurrence of a repeat keep it (they're copies); an edit in the app UI clears it. Shown as the
     * "Written by …" label in the list and as the notification's subText (EU-AI-OUTPUT-MARKING-SPEC E1).
     * Stored as `ai_written` only when true; absent = false (older files).
     */
    val aiWritten: Boolean = false,
) {
    /** When the alarm should go off next: the snooze if one is pending and earlier, else the occurrence. */
    val nextFireMillis: Long get() = snoozeAtMillis?.let { minOf(it, triggerAtMillis) } ?: triggerAtMillis

    fun zone(fallback: ZoneId): ZoneId = zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: fallback

    fun anchorIn(zone: ZoneId): LocalDateTime = anchor ?: Instant.ofEpochMilli(triggerAtMillis).atZone(zone).toLocalDateTime()

    /** Local date of the pending occurrence in [zone]. */
    fun occurrenceDate(zone: ZoneId): LocalDate = Instant.ofEpochMilli(triggerAtMillis).atZone(zone).toLocalDate()

    /** Public result shape (ToolResult.data). */
    fun toJson(zone: ZoneId): JSONObject =
        JSONObject()
            .put("id", id)
            .put("text", text)
            .put(
                "at",
                Instant
                    .ofEpochMilli(triggerAtMillis)
                    .atZone(zone)
                    .toOffsetDateTime()
                    .toString(),
            ).put("at_epoch_ms", triggerAtMillis)
            .put("repeat", repeat.toJsonOrNull() ?: JSONObject.NULL)
            .put("repeat_label", ReminderTime.repeatLabel(repeat, anchorIn(zone(zone))))
            .put("missed", missed)
            .put("ai_written", aiWritten)
            .apply { snoozeAtMillis?.let { put("snoozed_until_epoch_ms", it) } }

    internal fun toStorageJson(): JSONObject =
        JSONObject()
            .put("id", id)
            .put("text", text)
            .put("at_epoch_ms", triggerAtMillis)
            .put("created_at_epoch_ms", createdAtMillis)
            .apply {
                repeat.toJsonOrNull()?.let { put("repeat", it) }
                zoneId?.let { put("zone", it) }
                if (missed) put("missed", true)
                anchor?.let { put("anchor", it.toString()) }
                if (occurrence != 1) put("occurrence", occurrence)
                snoozeAtMillis?.let { put("snooze_at_epoch_ms", it) }
                if (aiWritten) put("ai_written", true)
            }

    internal companion object {
        /**
         * Reads schema v1 (`"repeat":"none"|"daily"|"weekly"` or absent) and v2 (`"repeat":{...}` or absent). A v2 rule
         * without `interval` (every file written before it existed) is interval 1; an out-of-range value also reads as 1.
         */
        fun fromStorageJson(o: JSONObject) =
            Reminder(
                id = o.getString("id"),
                text = o.getString("text"),
                triggerAtMillis = o.getLong("at_epoch_ms"),
                repeat = repeatFromStorage(o.opt("repeat")),
                createdAtMillis = o.optLong("created_at_epoch_ms", 0L),
                zoneId = o.optString("zone", "").ifBlank { null },
                missed = o.optBoolean("missed", false),
                anchor = o.optString("anchor", "").ifBlank { null }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
                occurrence = o.optInt("occurrence", 1).coerceAtLeast(1),
                snoozeAtMillis = if (o.has("snooze_at_epoch_ms")) o.optLong("snooze_at_epoch_ms") else null,
                aiWritten = o.optBoolean("ai_written", false),
            )

        private fun repeatFromStorage(v: Any?): Repeat =
            when (v) {
                null, JSONObject.NULL -> Repeat.NONE
                is String -> Repeat.fromWire(v) ?: Repeat.NONE
                is JSONObject -> {
                    val freq = Freq.fromWire(v.optString("freq")) ?: return Repeat.NONE
                    val days = v.optJSONArray("days") ?: JSONArray()
                    Repeat(
                        freq = freq,
                        days =
                            (0 until days.length())
                                .mapNotNull { i -> DayOfWeek.entries.firstOrNull { it.name.take(3) == days.optString(i) } }
                                .toSet(),
                        until = v.optString("until", "").ifBlank { null }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                        count = if (v.has("count")) v.optInt("count").takeIf { it > 0 } else null,
                        interval = v.optInt("interval", 1).takeIf { it in 1..Repeat.maxInterval(freq) } ?: 1,
                    )
                }
                else -> Repeat.NONE
            }
    }
}
