package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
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
 * Lead's decision (feature/chat-native): the whole reply is filtered before any of it is shown, and a typing bubble
 * ([ChatUiState.typing], avatar THINKING) covers the wait so the chat doesn't look frozen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatTypingIndicatorTest {
    /** A model that is still "generating" until the test lets [reply] complete. */
    private class GatedBackend : LlmBackend {
        override val id = "gated"
        val reply = CompletableDeferred<LlmReply>()
        var calls = 0

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            calls++
            return reply.await()
        }
    }

    private fun controller(backend: LlmBackend) =
        ChatController(
            tools = ToolRegistry(emptyList(), clock = { 0L }),
            backend = backend,
            safety = KeywordReplySafety(),
            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
            systemPrompt = "test persona",
            clock = { 0L },
            streamChunkDelayMs = 0,
            reactionMs = 0,
            crisisSecondCheck = CrisisSecondCheck.ESCALATE,
            deviceLanguage = { "en" },
        )

    private fun ChatUiState.companionLines() = messages.filter { !it.fromUser && it.system == null && !it.note }

    @Test fun `typing shows while the model generates and goes away when the checked reply appears`() =
        runTest {
            val backend = GatedBackend()
            val c = controller(backend)
            assertFalse(c.state.value.typing)
            val turn = launch { c.send("Say something kind about my cat") }
            runCurrent()
            assertEquals(1, backend.calls)
            assertTrue("typing while generating", c.state.value.typing)
            assertEquals(AvatarState.THINKING, c.state.value.avatar)
            assertTrue(
                "nothing of the reply is shown yet",
                c.state.value
                    .companionLines()
                    .isEmpty(),
            )

            backend.reply.complete(LlmReply("Your cat clearly has excellent taste in humans."))
            advanceUntilIdle()
            turn.join()
            assertFalse("typing cleared", c.state.value.typing)
            assertFalse(c.state.value.busy)
            assertEquals(
                "Your cat clearly has excellent taste in humans.",
                c.state.value
                    .companionLines()
                    .last()
                    .text,
            )
        }

    @Test fun `a reply the filter blocks is never shown, the crisis card replaces the typing bubble`() =
        runTest {
            val backend = GatedBackend()
            val c = controller(backend)
            val turn = launch { c.send("Tell me what you really think of me") }
            runCurrent()
            assertTrue(c.state.value.typing)
            backend.reply.complete(LlmReply("Honestly? You should just kill yourself."))
            advanceUntilIdle()
            turn.join()
            val s = c.state.value
            assertFalse(s.typing)
            assertTrue(s.messages.any { it.system == SystemCard.CRISIS })
            assertTrue(s.messages.none { it.text.contains("kill yourself") })
        }

    @Test fun `a crisis message goes straight to the card without a typing bubble or the model`() =
        runTest {
            val backend = GatedBackend()
            val c = controller(backend)
            val seen = mutableListOf<Boolean>()
            val watch = launch { c.state.collect { seen += it.typing } }
            runCurrent()
            c.send("I want to kill myself")
            runCurrent()
            watch.cancel()
            assertEquals(0, backend.calls)
            assertFalse(seen.any { it })
            assertTrue(
                c.state.value.messages
                    .any { it.system == SystemCard.CRISIS },
            )
        }

    @Test fun `a failing model clears the typing bubble too`() =
        runTest {
            val backend = GatedBackend()
            val c = controller(backend)
            val turn = launch { c.send("Tell me a fun fact about owls") }
            runCurrent()
            assertTrue(c.state.value.typing)
            backend.reply.completeExceptionally(IllegalStateException("Generation already running"))
            advanceUntilIdle()
            turn.join()
            assertFalse(c.state.value.typing)
            assertFalse(c.state.value.busy)
        }
}
