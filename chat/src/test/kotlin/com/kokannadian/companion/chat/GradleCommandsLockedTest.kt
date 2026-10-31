package com.kokannadian.companion.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA item 4 (2026-10-30): every Gradle command the repo runs or tells people to run holds /workspace/companion/.verify.lock
 * and starts only with the disk check passing and MemAvailable >= 4 GB (scripts/lib/lock-guard.sh, or scripts/verify.sh).
 */
class GradleCommandsLockedTest {
    private fun repo(path: String) = File("../$path")

    @Test fun `the device safety script and the one-off wrapper run Gradle through the lock guard`() {
        for (script in listOf("scripts/model-safety-device.sh", "scripts/gradle-locked.sh")) {
            val text = repo(script).readText()
            assertTrue(script, repo(script).canExecute())
            assertTrue(script, text.contains("source \"\$ROOT/scripts/lib/lock-guard.sh\""))
            assertTrue(script, Regex("""(?m)^lock_guard_enter "[\w.-]+"$""").containsMatchIn(text))
            assertTrue(script, text.contains("lock_guard_run \"\$LG_GRADLEW\" --no-daemon --max-workers=2"))
            assertFalse(script, Regex("""(?m)^\s*(?:exec\s+)?\./gradlew\b""").containsMatchIn(text))
        }
    }

    @Test fun `the docs show no bare gradlew command`() {
        for (doc in listOf("docs/MODELS.md", "docs/qa/pg13-prompts.md")) {
            val text = repo(doc).readText()
            // A command to copy: a ./gradlew line in a code block, or "run (it/them) with `./gradlew …`".
            assertFalse(doc, Regex("""(?mi)^\s*\./gradlew\b|\bwith `\./gradlew""").containsMatchIn(text))
        }
        assertTrue(repo("docs/MODELS.md").readText().contains("scripts/gradle-locked.sh :chat:assembleDebug -Pcompanion.chat.native=true"))
        assertTrue(repo("docs/qa/pg13-prompts.md").readText().contains("scripts/gradle-locked.sh :chat:testDebugUnitTest"))
    }
}
