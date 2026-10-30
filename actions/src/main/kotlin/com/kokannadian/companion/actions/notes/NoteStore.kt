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
) {
    fun toJson(): JSONObject =
        JSONObject()
            .put("id", id)
            .put("title", title ?: JSONObject.NULL)
            .put("body", body)
            .put("created_at_epoch_ms", createdAtMillis)

    internal companion object {
        fun fromJson(o: JSONObject) =
            Note(
                id = o.getString("id"),
                title = if (o.isNull("title")) null else o.optString("title"),
                body = o.getString("body"),
                createdAtMillis = o.optLong("created_at_epoch_ms"),
            )
    }
}

interface NoteStore {
    fun add(note: Note)

    fun all(): List<Note>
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

    companion object {
        const val FILE_NAME = "companion_notes.json"
    }
}
