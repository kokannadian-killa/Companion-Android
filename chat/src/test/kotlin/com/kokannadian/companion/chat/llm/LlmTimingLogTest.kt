package com.kokannadian.companion.chat.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** TEST_APK 10g's timing log: numbers only (R14), capped, app-private. */
class LlmTimingLogTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `keeps timing lines and drops anything else`() {
        val f = File(tmp.root, LlmTimingLog.FILE_NAME)
        val log = LlmTimingLog(f)
        log.append("generation ttft_ms=2140 total_ms=9050 chars=212 stopped=none")
        log.append("generation ttft_ms=none total_ms=60000 chars=0 stopped=first_token_timeout")
        log.append("generation ttft_ms=12 total_ms=9050 chars=212 stopped=none hi I want to hurt myself")
        log.append("user said: remind me to call mum")
        assertEquals(
            listOf(
                "generation ttft_ms=2140 total_ms=9050 chars=212 stopped=none",
                "generation ttft_ms=none total_ms=60000 chars=0 stopped=first_token_timeout",
            ),
            f.readLines(),
        )
    }

    @Test fun `keeps only the newest lines`() {
        val f = File(tmp.root, LlmTimingLog.FILE_NAME)
        val log = LlmTimingLog(f)
        repeat(LlmTimingLog.MAX_LINES + 7) { log.append("generation ttft_ms=$it total_ms=$it chars=1 stopped=none") }
        val lines = f.readLines()
        assertEquals(LlmTimingLog.MAX_LINES, lines.size)
        assertEquals("generation ttft_ms=7 total_ms=7 chars=1 stopped=none", lines.first())
    }

    @Test fun `the backend's real line matches the shape`() {
        // The format LocalLlmBackend writes (GenerationTimeLimitTest checks the backend side).
        val line = "generation ttft_ms=0 total_ms=45000 chars=80 stopped=generation_timeout"
        assertFalse(LlmTimingLog.SHAPE.matches("$line\n"))
        assertEquals(true, LlmTimingLog.SHAPE.matches(line))
    }
}
