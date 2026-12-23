package com.kokannadian.companion.actions.reminders

import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException

/** Persistence for scheduled reminders. Implementations must be thread-safe. */
interface ReminderStore {
    fun all(): List<Reminder>
    fun get(id: String): Reminder?
    fun upsert(reminder: Reminder)
    fun remove(id: String): Boolean
}

/**
 * Small JSON file store in app-private storage (no Room/KSP dependency; reminders are few).
 * Writes are atomic via [AtomicFile]. Swap for Room if the lead's :data layer standardises on it.
 */
class JsonFileReminderStore(file: File) : ReminderStore {
    private val atomic = AtomicFile(file)
    private val lock = Any()
    private var cache: LinkedHashMap<String, Reminder>? = null

    override fun all(): List<Reminder> = synchronized(lock) { load().values.sortedBy { it.triggerAtMillis } }

    override fun get(id: String): Reminder? = synchronized(lock) { load()[id] }

    override fun upsert(reminder: Reminder) = synchronized(lock) {
        val map = load()
        map[reminder.id] = reminder
        save(map)
    }

    override fun remove(id: String): Boolean = synchronized(lock) {
        val map = load()
        val removed = map.remove(id) != null
        if (removed) save(map)
        removed
    }

    private fun load(): LinkedHashMap<String, Reminder> {
        cache?.let { return it }
        val map = LinkedHashMap<String, Reminder>()
        val text = try {
            String(atomic.readFully(), Charsets.UTF_8)
        } catch (_: FileNotFoundException) {
            ""
        }
        if (text.isNotBlank()) {
            val arr = runCatching { JSONObject(text).getJSONArray("reminders") }.getOrElse { JSONArray() }
            for (i in 0 until arr.length()) {
                runCatching { Reminder.fromStorageJson(arr.getJSONObject(i)) }.getOrNull()?.let { map[it.id] = it }
            }
        }
        cache = map
        return map
    }

    private fun save(map: Map<String, Reminder>) {
        val arr = JSONArray()
        map.values.forEach { arr.put(it.toStorageJson()) }
        val bytes = JSONObject().put("version", 1).put("reminders", arr).toString().toByteArray(Charsets.UTF_8)
        val out = atomic.startWrite()
        try {
            out.write(bytes)
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            cache = null // force reload from disk on next access
            throw e
        }
    }

    companion object {
        const val FILE_NAME = "companion_reminders.json"
    }
}
