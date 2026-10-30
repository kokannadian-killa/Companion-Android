package com.kokannadian.companion.actions.reminders

import com.kokannadian.companion.actions.internal.JsonFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Persistence for scheduled reminders (survives process death and reboot). Thread-safe. */
interface ReminderStore {
    fun all(): List<Reminder>

    fun get(id: String): Reminder?

    fun upsert(reminder: Reminder)

    fun remove(id: String): Boolean
}

/** JSON file in app-private storage (`filesDir/companion_reminders.json`), schema [SCHEMA_VERSION]. No Room/KSP: reminders are few. */
class JsonFileReminderStore(
    file: File,
) : ReminderStore {
    private val json = JsonFile(file)
    private val lock = Any()
    private var cache: LinkedHashMap<String, Reminder>? = null

    override fun all(): List<Reminder> = synchronized(lock) { load().values.sortedBy { it.triggerAtMillis } }

    override fun get(id: String): Reminder? = synchronized(lock) { load()[id] }

    override fun upsert(reminder: Reminder) =
        synchronized(lock) {
            val map = load()
            map[reminder.id] = reminder
            save(map)
        }

    override fun remove(id: String): Boolean =
        synchronized(lock) {
            val map = load()
            val removed = map.remove(id) != null
            if (removed) save(map)
            removed
        }

    private fun load(): LinkedHashMap<String, Reminder> {
        cache?.let { return it }
        val map = LinkedHashMap<String, Reminder>()
        val arr = json.read()?.optJSONArray("reminders") ?: JSONArray()
        for (i in 0 until arr.length()) {
            runCatching { Reminder.fromStorageJson(arr.getJSONObject(i)) }.getOrNull()?.let { map[it.id] = it }
        }
        cache = map
        return map
    }

    private fun save(map: Map<String, Reminder>) {
        val arr = JSONArray()
        map.values.forEach { arr.put(it.toStorageJson()) }
        try {
            json.write(JSONObject().put("version", SCHEMA_VERSION).put("reminders", arr))
        } catch (e: Exception) {
            cache = null // reload from disk next time
            throw e
        }
    }

    companion object {
        const val FILE_NAME = "companion_reminders.json"

        /**
         * File schema. v1 (#21): `repeat` was a string ("none" | "daily" | "weekly"), no anchor/occurrence/snooze.
         * v2: `repeat` is the rule object ({"freq",...}) or absent, plus optional `anchor`, `occurrence` and
         * `snooze_at_epoch_ms`. v1 files load unchanged ([Reminder.fromStorageJson] reads both) and are rewritten as v2
         * on the next save; nothing is converted eagerly, so a failed write never loses a reminder.
         */
        const val SCHEMA_VERSION = 2
    }
}
