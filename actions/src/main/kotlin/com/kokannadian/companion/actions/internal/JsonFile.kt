package com.kokannadian.companion.actions.internal

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * A small JSON document in app-private storage, written atomically (temp file synced to disk, then renamed) so a
 * crash or power loss mid-write never leaves a half-written or empty file. Plain java.nio, so it works in JVM unit tests.
 */
internal class JsonFile(
    private val file: File,
    /** Flushes the temp file to the storage device; tests watch it to check the order. */
    private val sync: (FileOutputStream) -> Unit = { it.fd.sync() },
) {
    fun read(): JSONObject? {
        if (!file.exists()) return null
        return runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull()
    }

    fun write(doc: JSONObject) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(doc.toString().toByteArray(Charsets.UTF_8))
            // On disk before the rename: otherwise a power loss right after it can leave an empty file (all lost).
            sync(out)
        }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
