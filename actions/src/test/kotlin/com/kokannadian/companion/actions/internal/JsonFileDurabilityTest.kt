package com.kokannadian.companion.actions.internal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** JsonFile's write is durable: the temp file is complete and synced to disk before it replaces the real one. */
class JsonFileDurabilityTest {
    @get:Rule val dir = TemporaryFolder()

    @Test fun tempFileIsSyncedWithTheWholeDocumentBeforeTheRename() {
        val target = File(dir.root, "doc.json")
        JsonFile(target).write(JSONObject().put("v", 1))
        val seen = mutableListOf<String>()
        JsonFile(target, sync = { out ->
            out.flush()
            seen += File(dir.root, "doc.json.tmp").readText()
            seen += target.readText()
            out.fd.sync()
        }).write(JSONObject().put("v", 2))

        assertEquals("synced once", 2, seen.size)
        assertEquals("the temp file holds the whole new document when synced", 2, JSONObject(seen[0]).getInt("v"))
        assertEquals("the real file is untouched until after the sync", 1, JSONObject(seen[1]).getInt("v"))
        assertEquals(2, JsonFile(target).read()!!.getInt("v"))
        assertFalse(File(dir.root, "doc.json.tmp").exists())
    }

    @Test fun aFailedSyncThrowsAndKeepsThePreviousFile() {
        val target = File(dir.root, "doc.json")
        JsonFile(target).write(JSONObject().put("v", 1))
        val thrown = runCatching { JsonFile(target, sync = { throw IOException("sync failed") }).write(JSONObject().put("v", 2)) }
        assertTrue(thrown.exceptionOrNull() is IOException)
        assertEquals(1, JsonFile(target).read()!!.getInt("v"))
    }
}
