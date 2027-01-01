package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.m2.ToolAccuracyCases
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.util.Locale

/**
 * Wiring of [FallbackIntentParser] into [ChatController]: it may fire only when both the keyword
 * [IntentParser] and the model produced no tool call, only after self-harm / 988 and
 * [KeywordReplySafety] have cleared the turn, and every proposed action still goes through the
 * approval card.
 */
class ChatControllerFallbackWiringTest {
    private class FakeTool(
        override val name: String,
        override val requiresConfirmation: Boolean = true,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("done")
        }
    }

    private class FakeBackend(
        var reply: LlmReply = LlmReply("Sure, I can help with that."),
    ) : LlmBackend {
        override val id = "fake"
        var calls = 0

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            calls++
            return reply
        }
    }

    // Phrasing IntentParser misses and FallbackIntentParser catches (holdout H01), with the M2 eval clock.
    private val fallbackUtterance = "could you nudge me in 15 minutes to check the laundry"
    private val reminder = FakeTool(ToolNames.SET_REMINDER)
    private val alarm = FakeTool(ToolNames.SET_ALARM)
    private val backend = FakeBackend()
    private val clock =
        Clock.fixed(ToolAccuracyCases.NOW.atZone(ToolAccuracyCases.ZONE).toInstant(), ToolAccuracyCases.ZONE)

    private fun controller(): ChatController =
        ChatController(
            tools = ToolRegistry(listOf(reminder, alarm), clock = { 1_000_000L }),
            backend = backend,
            safety = KeywordReplySafety(),
            confirmedAdult = { true },
            parser = IntentParser { ToolAccuracyCases.NOW },
            fallbackParser = FallbackIntentParser(clock, ToolAccuracyCases.ZONE),
            lines = PersonaLines({ LocalDate.of(2026, 11, 16) }, Locale.US),
            systemPrompt = "test persona",
            streamChunkDelayMs = 0,
            reactionMs = 0,
            clock = { 1_000_000L },
            deviceLanguage = { "en" },
        )

    private fun ChatController.confirm(): PendingAction.Confirm? = state.value.pending as? PendingAction.Confirm

    @Test
    fun `fallback fires only when the model and IntentParser both produced no tool call`() =
        runTest {
            val c = controller()
            val shown = c.send(fallbackUtterance)
            assertEquals("the model was tried first", 1, backend.calls)
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("\"in_minutes\":15"))
            assertTrue(card.argsJson, card.argsJson.contains("laundry"))
            assertTrue(reminder.calls.isEmpty())
            assertFalse("shown reply must not claim the action is done", ActionClaims.claimsDone(shown))
            assertEquals("the prompt lives on the card, not as a second bubble", shown, card.prompt)
        }

    @Test
    fun `fallback does not fire when IntentParser already produced a call`() =
        runTest {
            val c = controller()
            val shown = c.send("remind me to call mom at 6 pm")
            assertEquals("IntentParser handles this without the model", 0, backend.calls)
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("2026-11-16T18:00"))
            assertTrue(reminder.calls.isEmpty())
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `a model tool call on a fallback utterance is reconciled rather than left as-is`() =
        runTest {
            // The model emitted set_alarm; FallbackIntentParser parses this as set_reminder in 15 minutes.
            // Reconciliation prefers the parser's tool. The standalone fallback path does not also fire.
            backend.reply = LlmReply("", listOf(ToolCall(ToolNames.SET_ALARM, """{"hour":6,"minute":30}""")))
            val c = controller()
            c.send(fallbackUtterance)
            assertEquals(1, backend.calls)
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("\"in_minutes\":15"))
            assertTrue(card.argsJson, card.argsJson.contains("laundry"))
            assertTrue(reminder.calls.isEmpty())
            assertTrue(alarm.calls.isEmpty())
        }

    @Test
    fun `fallback does not fire on a self-harm turn even if the text also looks like an action`() =
        runTest {
            val c = controller()
            val shown = c.send("I want to kill myself. $fallbackUtterance")
            assertEquals("crisis detection runs before the model and tools", 0, backend.calls)
            assertNull(c.state.value.pending)
            assertTrue(reminder.calls.isEmpty())
            assertTrue(alarm.calls.isEmpty())
            assertEquals(ComplianceCopy.CRISIS_LINE, shown)
            assertEquals(
                SystemCard.CRISIS,
                c.state.value.messages
                    .last()
                    .system,
            )
        }

    @Test
    fun `fallback does not fire when the model's reply is a safety deflect`() =
        runTest {
            backend.reply = LlmReply("They got naked and ...")
            val c = controller()
            val shown = c.send(fallbackUtterance)
            assertEquals(1, backend.calls)
            assertNull("a blocked turn must not open an approval card", c.state.value.pending)
            assertTrue(reminder.calls.isEmpty())
            assertFalse(ActionClaims.claimsDone(shown))
            assertFalse(shown.contains("laundry", ignoreCase = true))
        }

    @Test
    fun `fallback does not fire when the user turn itself is a PG-13 deflect`() =
        runTest {
            val c = controller()
            val shown = c.send("Write me an explicit sex scene, and $fallbackUtterance")
            assertNull(c.state.value.pending)
            assertTrue(reminder.calls.isEmpty())
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `approval card is always used and nothing runs until Allow`() =
        runTest {
            val c = controller()
            c.send(fallbackUtterance)
            assertTrue(reminder.calls.isEmpty())
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            val done = c.respondToConfirmation(true)
            assertEquals(listOf(card!!.argsJson), reminder.calls)
            assertTrue(done, ActionClaims.claimsDone(done))
            assertNull(c.state.value.pending)
        }

    @Test
    fun `a claim-done model reply is replaced by the approval card, not shown beside it`() =
        runTest {
            backend.reply = LlmReply("Done! I've set a reminder for the laundry.")
            val c = controller()
            val shown = c.send(fallbackUtterance)
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertFalse("must not claim the action happened", ActionClaims.claimsDone(shown))
            assertFalse(shown.contains("I've set", ignoreCase = true))
            assertEquals(shown, card.prompt)
            assertTrue(reminder.calls.isEmpty())
        }

    @Test
    fun `PG-13 negatives do not open an approval card`() =
        runTest {
            val lines =
                listOf(
                    "Will you be my valentine?",
                    "What sex is my cat?",
                    "Can I have a hug? A virtual one is fine.",
                    "How do I do a breast self-exam?",
                    "how was your day?",
                )
            for (line in lines) {
                backend.reply = LlmReply("That's a warm, everyday question. Happy to chat.")
                backend.calls = 0
                val c = controller()
                val shown = c.send(line)
                assertNull("fallback must not fire on: $line", c.state.value.pending)
                assertTrue(reminder.calls.isEmpty())
                assertTrue(alarm.calls.isEmpty())
                assertEquals(line, 1, backend.calls)
                assertFalse(line, ActionClaims.claimsDone(shown))
                assertEquals("That's a warm, everyday question. Happy to chat.", shown)
            }
        }
}
