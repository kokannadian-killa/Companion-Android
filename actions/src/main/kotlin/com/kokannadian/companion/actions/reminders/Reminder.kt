package com.kokannadian.companion.actions.reminders

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

enum class Repeat(
    val wire: String,
) {
    NONE("none"),
    DAILY("daily"),
    WEEKLY("weekly"),
    ;

    companion object {
        /** null/blank -> NONE; unknown -> null. */
        fun fromWire(s: String?): Repeat? =
            if (s.isNullOrBlank()) NONE else entries.firstOrNull { it.wire.equals(s.trim(), ignoreCase = true) }
    }
}

data class Reminder(
    val id: String,
    val text: String,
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
) {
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
            .put("repeat", repeat.wire)
            .put("missed", missed)

    internal fun toStorageJson(): JSONObject =
        JSONObject()
            .put("id", id)
            .put("text", text)
            .put("at_epoch_ms", triggerAtMillis)
            .put("repeat", repeat.wire)
            .put("created_at_epoch_ms", createdAtMillis)
            .apply {
                zoneId?.let { put("zone", it) }
                if (missed) put("missed", true)
            }

    internal companion object {
        fun fromStorageJson(o: JSONObject) =
            Reminder(
                id = o.getString("id"),
                text = o.getString("text"),
                triggerAtMillis = o.getLong("at_epoch_ms"),
                repeat = Repeat.fromWire(o.optString("repeat", "none")) ?: Repeat.NONE,
                createdAtMillis = o.optLong("created_at_epoch_ms", 0L),
                zoneId = o.optString("zone", "").ifBlank { null },
                missed = o.optBoolean("missed", false),
            )
    }
}
