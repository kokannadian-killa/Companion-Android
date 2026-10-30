package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/** QA follow-up 4 to #126: a wall-clock limit on generation, a clean native stop, an honest message, a local TTFT log. */
class GenerationTimeLimitTest {
    /** Emits [chunks] [gapMs] apart after [firstDelayMs], then hangs (until cancelled) if [hang]. */
    private class TimedEngine(
        private val firstDelayMs: Long,
        private val chunks: List<String>,
        private val gapMs: Long = 100,
        private val hang: Boolean = true,
    ) : LlmEngine {
        var cancels = 0
        var flowCancelled = false
        override val isLoaded = true

        override suspend fun load(config: ModelConfig) = Unit

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> =
            flow {
                try {
                    delay(firstDelayMs)
                    chunks.forEach {
                        emit(it)
                        delay(gapMs)
                    }
                    if (hang) awaitCancellation()
                } finally {
                    flowCancelled = true
                }
            }

        override fun cancel() {
            cancels++
        }

        override suspend fun unload() = Unit
    }

    private val logs = mutableListOf<String>()
    private val msgs = listOf(ChatMessage(ChatMessage.Role.USER, "hi"))

    private fun backend(e: LlmEngine) = LocalLlmBackend(e, clock = { 0L }, log = { logs += it })

    @Test fun `the limits are the documented constants`() {
        assertEquals(60_000L, LocalLlmBackend.FIRST_TOKEN_TIMEOUT_MS)
        assertEquals(45_000L, LocalLlmBackend.GENERATION_TIMEOUT_MS)
    }

    @Test fun `no first token within the limit - generation stopped and an honest timeout`() =
        runTest {
            val e = TimedEngine(firstDelayMs = 10 * 60_000L, chunks = listOf("Hello"))
            val t0 = testScheduler.currentTime
            val err = runCatching { backend(e).complete(msgs, null) }.exceptionOrNull()
            assertTrue(err.toString(), err is GenerationTimeoutException)
            assertEquals(LocalLlmBackend.FIRST_TOKEN_TIMEOUT_MS, testScheduler.currentTime - t0)
            assertTrue("native generation cancelled", e.cancels >= 1 && e.flowCancelled)
            assertTrue(logs.single(), logs.single().contains("ttft_ms=none") && logs.single().contains("stopped=first_token_timeout"))
        }

    @Test fun `a reply still running at the limit keeps its last full sentence`() =
        runTest {
            val e = TimedEngine(firstDelayMs = 2_000, chunks = listOf("Owls are great hunters. ", "They can turn their heads ab"))
            val r = backend(e).complete(msgs, null)
            assertEquals("Owls are great hunters.", r.text)
            assertTrue(e.cancels >= 1 && e.flowCancelled)
            assertTrue(logs.single(), logs.single().contains("stopped=generation_timeout"))
        }

    @Test fun `nothing usable at the limit - the controller says it took too long`() =
        runTest {
            val e = TimedEngine(firstDelayMs = 1_000, chunks = listOf("Well, so"))
            val c =
                ChatController(
                    tools = ToolRegistry(emptyList(), clock = { 0L }),
                    backend = backend(e),
                    safety = KeywordReplySafety(),
                    parser = IntentParser { LocalDateTime.of(2026, 10, 30, 14, 0) },
                    lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US),
                    systemPrompt = "test persona",
                    clock = { 0L },
                    streamChunkDelayMs = 0,
                    reactionMs = 0,
                    crisisSecondCheck = CrisisSecondCheck.ESCALATE,
                    deviceLanguage = { "en" },
                )
            assertEquals(ChatController.GENERATION_TIMEOUT_REPLY, c.send("tell me a story"))
        }

    @Test fun `a normal reply is untouched and its time to first token is logged`() =
        runTest {
            var now = 0L
            val e = TimedEngine(firstDelayMs = 0, chunks = listOf("Hi ", "there!"), hang = false)
            val b =
                LocalLlmBackend(e, clock = {
                    now += 700
                    now
                }, log = { logs += it })
            assertEquals("Hi there!", b.complete(msgs, null).text)
            assertEquals(0, e.cancels)
            assertTrue(logs.single(), logs.single().startsWith("generation ttft_ms=700 ") && logs.single().contains("stopped=none"))
        }

    @Test fun `usable text needs a full sentence`() {
        assertNull(LocalLlmBackend.usableText("Well, so"))
        assertNull(LocalLlmBackend.usableText("Ok."))
        assertEquals("That's a good one!", LocalLlmBackend.usableText("That's a good one! And then the"))
    }
}
