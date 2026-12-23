package com.kokannadian.companion.actions.reminders

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

enum class Repeat(val wire: String) {
    NONE("none"), DAILY("daily"), WEEKLY("weekly");

    companion object {
        fun fromWire(s: String?): Repeat? = if (s == null) NONE else entries.firstOrNull { it.wire.equals(s.trim(), ignoreCase = true) }
    }
}

data class Reminder(
    val id: String,
    val message: String,
    val triggerAtMillis: Long,
    val repeat: Repeat = Repeat.NONE,
    val createdAtMillis: Long,
) {
    fun toJson(zone: ZoneId): JSONObject = JSONObject()
        .put("id", id)
        .put("message", message)
        .put("trigger_at", Instant.ofEpochMilli(triggerAtMillis).atZone(zone).toOffsetDateTime().toString())
        .put("trigger_at_epoch_ms", triggerAtMillis)
        .put("repeat", repeat.wire)

    internal fun toStorageJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("message", message)
        .put("trigger_at_epoch_ms", triggerAtMillis)
        .put("repeat", repeat.wire)
        .put("created_at_epoch_ms", createdAtMillis)

    internal companion object {
        fun fromStorageJson(o: JSONObject) = Reminder(
            id = o.getString("id"),
            message = o.getString("message"),
            triggerAtMillis = o.getLong("trigger_at_epoch_ms"),
            repeat = Repeat.fromWire(o.optString("repeat", "none")) ?: Repeat.NONE,
            createdAtMillis = o.optLong("created_at_epoch_ms", 0L),
        )
    }
}
