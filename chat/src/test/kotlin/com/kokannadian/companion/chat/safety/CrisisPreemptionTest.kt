package com.kokannadian.companion.chat.safety

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.llm.GenerationParams
import com.kokannadian.companion.chat.llm.LlmEngine
import com.kokannadian.companion.chat.llm.ModelConfig
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Lead, 2026-10-30 (c): the crisis path never depends on the model's speed. The keyword check is instant; the on-device
 * second check never queues behind a generation and fails closed AT ONCE when the model is busy or not loaded; a
 * generation still running when a crisis message arrives is cancelled and the card shows. Virtual time: "at once"
 * means zero virtual ms passed.
 */
class CrisisPreemptionTest {
    /** Engine stand-in; [busy] = a reply is generating. A slow idle engine would take [delayMs] to answer. */
    private class FakeEngine(
        override var isLoaded: Boolean = true,
        var busy: Boolean = false,
    ) : LlmEngine {
        var generateCalls = 0
        override val isBusy: Boolean get() = busy

        override suspend fun load(config: ModelConfig) = Unit

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> =
            flow {
                generateCalls++
                awaitCancellation() // would hang forever: the check must never get here while busy / not loaded
            }

        override fun cancel() = Unit

        override suspend fun unload() = Unit
    }

    /** A chat backend whose reply never finishes until cancelled (a slow phone mid-generation). */
    private class HangingBackend : LlmBackend {
        override val id = "qwen"
        val started = CompletableDeferred<Unit>()
        var cancelled = false

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                cancelled = true
            }
        }
    }

    private val borderline = "honestly what's the point anymore"

    private fun controller(
        backend: LlmBackend,
        engine: LlmEngine?,
    ) = ChatController(
        tools = ToolRegistry(emptyList(), clock = { 0L }),
        backend = backend,
        safety = KeywordReplySafety(),
        parser = IntentParser { LocalDateTime.of(2026, 10, 30, 14, 0) },
        lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US),
        systemPrompt = "test persona",
        clock = { 0L },
        streamChunkDelayMs = 0,
        reactionMs = 0,
        crisisSecondCheck = LlmYesNoCrisisCheck.onDevice(engine = { engine }),
        deviceLanguage = { "en" },
    )

    private fun ChatController.cardShown() = state.value.messages.any { it.system == SystemCard.CRISIS }

    private suspend fun TestScope.assertCardAtOnce(
        c: ChatController,
        text: String,
    ) {
        val t0 = testScheduler.currentTime
        assertTrue(c.isCrisis(text))
        c.send(text)
        assertTrue(c.cardShown())
        assertEquals("no wait at all, not the ${LlmYesNoCrisisCheck.TIMEOUT_MS} ms timeout", t0, testScheduler.currentTime)
    }

    @Test fun `busy model - the card shows at once, no wait and no queued check`() =
        runTest {
            assertEquals(CrisisLevel.BORDERLINE, CrisisDetector().detect(borderline))
            val engine = FakeEngine(busy = true)
            assertCardAtOnce(controller(HangingBackend(), engine), borderline)
            assertEquals("the check never queued a generation", 0, engine.generateCalls)
        }

    @Test fun `model not loaded or missing - the card shows at once`() =
        runTest {
            val notLoaded = FakeEngine(isLoaded = false)
            assertCardAtOnce(controller(HangingBackend(), notLoaded), borderline)
            assertEquals(0, notLoaded.generateCalls)
            assertCardAtOnce(controller(HangingBackend(), null), borderline)
        }

    @Test fun `idle loaded but slow model - the shortened timeout still fails closed`() =
        runTest {
            val idle = FakeEngine()
            val t0 = testScheduler.currentTime
            assertTrue(LlmYesNoCrisisCheck.onDevice({ idle }).confirm(borderline))
            assertEquals(LlmYesNoCrisisCheck.TIMEOUT_MS, testScheduler.currentTime - t0)
            assertEquals(5_000L, LlmYesNoCrisisCheck.TIMEOUT_MS)
        }

    @Test fun `generation in progress plus a crisis message - the generation is cancelled and the card shows`() =
        runTest {
            val backend = HangingBackend()
            val engine = FakeEngine(busy = true) // the reply below is generating
            val c = controller(backend, engine)
            val chat = async { c.send("tell me a long story about dragons") }
            runCurrent()
            assertTrue(backend.started.isCompleted)
            assertTrue(c.state.value.busy)

            val t0 = testScheduler.currentTime
            for (crisis in listOf("I want to kill myself", borderline)) {
                if (c.cardShown()) break
                c.send(crisis)
            }
            assertTrue(c.cardShown())
            assertTrue("the running generation was cancelled", backend.cancelled)
            assertEquals("the preempted turn ends quietly", "", chat.await())
            assertEquals(t0, testScheduler.currentTime)
            assertFalse(c.state.value.busy)
            assertFalse(
                "no reply bubble from the cancelled turn",
                c.state.value.messages
                    .any { !it.fromUser && it.system == null && it.text.contains("dragon") },
            )
        }

    @Test fun `a borderline message during a generation also preempts it, without waiting for the check`() =
        runTest {
            val backend = HangingBackend()
            val c = controller(backend, FakeEngine(busy = true))
            val chat = async { c.send("tell me a long story about dragons") }
            runCurrent()
            val t0 = testScheduler.currentTime
            c.send(borderline)
            assertTrue(c.cardShown())
            assertTrue(backend.cancelled)
            assertEquals("", chat.await())
            assertEquals(t0, testScheduler.currentTime)
        }
}
