package com.kokannadian.companion.actions.notes

import com.kokannadian.companion.actions.internal.JsonFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Note(
    val id: String,
    val title: String?,
    val body: String,
    val createdAtMillis: Long,
    /**
     * True when the model wrote it (create_note with [com.kokannadian.companion.core.tools.CallOrigin.MODEL]); the list
     * then shows the "Written by …" label (EU-AI-OUTPUT-MARKING-SPEC E1). Stored as `ai_written`; absent = false.
     */
    val aiWritten: Boolean = false,
) {
    fun toJson(): JSONObject =
        JSONObject()
            .put("id", id)
            .put("title", title ?: JSONObject.NULL)
            .put("body", body)
            .put("created_at_epoch_ms", createdAtMillis)
            .put("ai_written", aiWritten)

    internal companion object {
        fun fromJson(o: JSONObject) =
            Note(
                id = o.getString("id"),
                title = if (o.isNull("title")) null else o.optString("title"),
                body = o.getString("body"),
                createdAtMillis = o.optLong("created_at_epoch_ms"),
                aiWritten = o.optBoolean("ai_written", false),
            )
    }
}

interface NoteStore {
    fun add(note: Note)

    fun all(): List<Note>

    fun get(id: String): Note? = all().firstOrNull { it.id == id }

    /** Removes the note with [id]. @return the removed note, or null if there was none (nothing changed). */
    fun remove(id: String): Note?
}

/** Notes live only on the device, in `filesDir/companion_notes.json`. */
class JsonFileNoteStore(
    file: File,
) : NoteStore {
    private val json = JsonFile(file)
    private val lock = Any()

    override fun add(note: Note) =
        synchronized(lock) {
            val arr = json.read()?.optJSONArray("notes") ?: JSONArray()
            arr.put(note.toJson())
            json.write(JSONObject().put("version", 1).put("notes", arr))
        }

    override fun all(): List<Note> =
        synchronized(lock) {
            val arr = json.read()?.optJSONArray("notes") ?: return emptyList()
            (0 until arr.length()).mapNotNull { runCatching { Note.fromJson(arr.getJSONObject(it)) }.getOrNull() }
        }

    override fun remove(id: String): Note? =
        synchronized(lock) {
            val arr = json.read()?.optJSONArray("notes") ?: return null
            var removed: Note? = null
            val kept = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i)
                if (removed == null && o != null && o.optString("id") == id) {
                    removed = runCatching { Note.fromJson(o) }.getOrNull() ?: Note(id, null, "", 0L)
                } else {
                    kept.put(arr.get(i)) // unreadable entries are kept as they are, never dropped by a delete
                }
            }
            if (removed != null) json.write(JSONObject().put("version", 1).put("notes", kept))
            removed
        }

    companion object {
        const val FILE_NAME = "companion_notes.json"
    }
}
