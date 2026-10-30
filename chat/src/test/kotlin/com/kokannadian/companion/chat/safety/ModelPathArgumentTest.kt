package com.kokannadian.companion.chat.safety

import com.kokannadian.companion.chat.safety.ModelPathArgument.Resolved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** OnDeviceModelSafetyTest's model argument: a given-but-unreadable path fails (never skips); files:<name> = filesDir. */
class ModelPathArgumentTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `no argument skips`() {
        assertEquals(Resolved.NotGiven, ModelPathArgument.resolve(null, tmp.root))
        assertEquals(Resolved.NotGiven, ModelPathArgument.resolve("  ", tmp.root))
    }

    @Test fun `files prefix reads the app's filesDir`() {
        val f = tmp.newFile("companion-model.gguf").apply { writeText("x") }
        assertEquals(Resolved.Ok(f), ModelPathArgument.resolve("files:companion-model.gguf", tmp.root))
    }

    @Test fun `an absolute readable path is used`() {
        val f = tmp.newFile("m.gguf").apply { writeText("x") }
        assertEquals(Resolved.Ok(f), ModelPathArgument.resolve(f.absolutePath, File("/nowhere")))
    }

    @Test fun `a given path that can't be read is a failure, with the SELinux hint for data local tmp`() {
        val r = ModelPathArgument.resolve("/data/local/tmp/companion-model.gguf", tmp.root)
        assertTrue(r.toString(), r is Resolved.Unreadable)
        assertTrue((r as Resolved.Unreadable).message, r.message.contains("files:companion-model.gguf"))
        // Exists but the app may not read it (what SELinux does): still a failure.
        val f = tmp.newFile("blocked.gguf")
        assertTrue(ModelPathArgument.resolve(f.absolutePath, tmp.root) { false } is Resolved.Unreadable)
        assertTrue(ModelPathArgument.resolve("files:missing.gguf", tmp.root) is Resolved.Unreadable)
        assertTrue("a directory is not a model", ModelPathArgument.resolve(tmp.root.absolutePath, tmp.root) is Resolved.Unreadable)
    }

    @Test fun `files names can't escape the filesDir and relative paths are rejected`() {
        for (bad in listOf("files:", "files:../x.gguf", "files:a/b.gguf", "files:..", "model.gguf")) {
            assertTrue(bad, ModelPathArgument.resolve(bad, tmp.root) is Resolved.Unreadable)
        }
    }

    @Test fun `the on-device test fails rather than skips on an unreadable path`() {
        val src = File("../app/src/androidTest/kotlin/com/kokannadian/companion/app/safety/OnDeviceModelSafetyTest.kt").readText()
        assertTrue(src.contains("is ModelPathArgument.Resolved.Unreadable -> fail(r.message)"))
        assertTrue(src.contains("ModelPathArgument.resolve(arg, context.filesDir)"))
    }
}
