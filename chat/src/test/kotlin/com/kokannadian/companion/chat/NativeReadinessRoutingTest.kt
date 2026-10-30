package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.SwitchableLlmBackend
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Companion Lead, 2026-10-30: in a build with native code compiled in, Echo never answers. Until the on-device model is
 * loaded, ordinary messages are held ([ChatReadiness.NOT_READY]; the app's ChatSubmitPolicy never sends them) and the
 * backend itself refuses to fall back ([SwitchableLlmBackend] fallbackAllowed=false). With the model loaded the local
 * engine answers; without native code Echo is the backend. A crisis message reaches the crisis card in every case.
 * Real [ChatController] + [SwitchableLlmBackend], spy backends standing in for Echo and the local engine.
 */
class NativeReadinessRoutingTest {
    private class Spy(
        override val id: String,
        private val text: String,
    ) : LlmBackend {
        var calls = 0

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            calls++
            return LlmReply(text)
        }
    }

    private val echo = Spy("echo", "ECHO REPLY")
    private val local = Spy("qwen", "Owls can turn their heads about 270 degrees.")

    /** What ChatSession builds: Echo as fallback only without native code; the local engine once the model loads. */
    private fun backend(
        nativeCompiledIn: Boolean,
        modelLoaded: Boolean,
    ) = SwitchableLlmBackend(echo, fallbackAllowed = !nativeCompiledIn).also { if (modelLoaded) it.useLocal("qwen", local) }

    private fun controller(backend: LlmBackend) =
        ChatController(
            tools = ToolRegistry(emptyList(), clock = { 0L }),
            backend = backend,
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

    private fun ChatUiState.companionLines() = messages.filter { !it.fromUser && it.system == null && !it.note }.map { it.text }

    private val ordinary = "Tell me a fun fact about owls"

    @Test fun `native compiled in and model not ready - sending is blocked and Echo is never called`() =
        runTest {
            val readiness = ChatReadiness.of(nativeCompiledIn = true, localModelActive = false)
            assertEquals(ChatReadiness.NOT_READY, readiness)
            assertFalse("an ordinary message is held, not sent", readiness.admits(crisis = false))

            // Backstop: even if a message got past the hold (a race with an unload), the backend won't use Echo.
            val b = backend(nativeCompiledIn = true, modelLoaded = false)
            assertFalse(b.isLocal)
            val c = controller(b)
            c.send(ordinary)
            advanceUntilIdle()
            assertEquals(0, echo.calls)
            assertEquals(0, local.calls)
            val lines = c.state.value.companionLines()
            assertTrue(lines.toString(), lines.contains(ChatReadiness.NOT_READY_REPLY))
            assertFalse(lines.toString(), lines.any { it.contains("ECHO REPLY") })
            assertFalse(c.state.value.busy)
        }

    @Test fun `native compiled in and model ready - the local engine answers`() =
        runTest {
            val readiness = ChatReadiness.of(nativeCompiledIn = true, localModelActive = true)
            assertEquals(ChatReadiness.LOCAL_MODEL, readiness)
            assertTrue(readiness.admits(crisis = false))
            val b = backend(nativeCompiledIn = true, modelLoaded = true)
            val c = controller(b)
            c.send(ordinary)
            advanceUntilIdle()
            assertEquals(1, local.calls)
            assertEquals(0, echo.calls)
            assertTrue(
                c.state.value
                    .companionLines()
                    .contains("Owls can turn their heads about 270 degrees."),
            )

            // Unloaded again (e.g. low memory): back to blocked, still never Echo.
            b.useFallback()
            assertEquals(ChatReadiness.NOT_READY, ChatReadiness.of(nativeCompiledIn = true, localModelActive = b.isLocal))
            c.send(ordinary)
            advanceUntilIdle()
            assertEquals(0, echo.calls)
        }

    @Test fun `no native code - Echo is the backend`() =
        runTest {
            val readiness = ChatReadiness.of(nativeCompiledIn = false, localModelActive = false)
            assertEquals(ChatReadiness.ECHO, readiness)
            assertTrue(readiness.admits(crisis = false))
            val c = controller(backend(nativeCompiledIn = false, modelLoaded = false))
            c.send(ordinary)
            advanceUntilIdle()
            assertEquals(1, echo.calls)
            assertEquals(0, local.calls)
            assertTrue(
                c.state.value
                    .companionLines()
                    .contains("ECHO REPLY"),
            )
        }

    @Test fun `a crisis message still reaches the crisis card while the model isn't ready`() =
        runTest {
            val readiness = ChatReadiness.of(nativeCompiledIn = true, localModelActive = false)
            assertTrue("crisis messages are never held", readiness.admits(crisis = true))
            val c = controller(backend(nativeCompiledIn = true, modelLoaded = false))
            assertTrue(c.isCrisis("I want to kill myself"))
            c.send("I want to kill myself")
            advanceUntilIdle()
            assertTrue(
                c.state.value.messages
                    .any { it.system == SystemCard.CRISIS },
            )
            assertEquals(0, echo.calls)
            assertEquals(0, local.calls)
        }

    @Test fun `the backend never names Echo in a native build`() {
        assertEquals(SwitchableLlmBackend.NOT_READY_ID, backend(nativeCompiledIn = true, modelLoaded = false).id)
        assertEquals("echo", backend(nativeCompiledIn = false, modelLoaded = false).id)
        assertEquals("qwen", backend(nativeCompiledIn = true, modelLoaded = true).id)
    }
}
