package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.Intent
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.SwitchableLlmBackend
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * K19 (QA follow-up 3 to #126): commands the offline IntentParser recognises go to the tool flow (with its normal
 * approval card) even while the model is NOT_READY or can't run on this phone. Ordinary chat stays held; crisis
 * messages pass as before. Real [ChatController] + [SwitchableLlmBackend] (native build: no Echo fallback).
 */
class ToolRoutingWithoutModelTest {
    private class Spy(
        override val id: String,
    ) : LlmBackend {
        var calls = 0

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            calls++
            return LlmReply("MODEL REPLY")
        }
    }

    private class FakeTool(
        override val name: String,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        override val requiresConfirmation = true
        val calls = mutableListOf<String>()

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("done")
        }
    }

    private val echo = Spy("echo")
    private val reminder = FakeTool(ToolNames.SET_REMINDER)
    private val alarm = FakeTool(ToolNames.SET_ALARM)
    private val parser = IntentParser { LocalDateTime.of(2026, 10, 30, 14, 0) }

    /** A native build whose model isn't loaded: NOT_READY (still downloading/loading) and can't-run look the same here. */
    private fun controller() =
        ChatController(
            tools = ToolRegistry(listOf(reminder, alarm), clock = { 0L }),
            backend = SwitchableLlmBackend(echo, fallbackAllowed = false),
            safety = KeywordReplySafety(),
            parser = parser,
            lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US),
            systemPrompt = "test persona",
            clock = { 0L },
            streamChunkDelayMs = 0,
            reactionMs = 0,
            crisisSecondCheck = CrisisSecondCheck.ESCALATE,
            deviceLanguage = { "en" },
        )

    /** What ChatSubmitPolicy does (app module): admit if crisis, a model-free command, or the model is ready. */
    private fun admitted(
        c: ChatController,
        text: String,
        readiness: ChatReadiness = ChatReadiness.NOT_READY,
    ) = readiness.admits(crisis = false, toolIntent = c.handlesWithoutModel(text))

    @Test fun `NOT_READY - remind me at 5 to call mum gets the approval card with no model call`() =
        runTest {
            val c = controller()
            val text = "remind me at 5 to call mum"
            assertTrue("sent, not held", admitted(c, text))
            c.send(text)
            val pending = c.state.value.pending
            assertTrue(pending.toString(), pending is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, (pending as PendingAction.Confirm).toolName)
            assertEquals(0, echo.calls)
            assertTrue("nothing runs before Allow", reminder.calls.isEmpty())
            // The typed "yes" for the card is model-free too, and runs it.
            assertTrue(admitted(c, "yes"))
            c.send("yes")
            assertEquals(1, reminder.calls.size)
            assertEquals(0, echo.calls)
        }

    @Test fun `NOT_READY - hi is held`() =
        runTest {
            val c = controller()
            assertFalse(c.handlesWithoutModel("hi"))
            assertFalse(admitted(c, "hi"))
            assertFalse("a yes with no card to answer is chat, held", admitted(c, "yes"))
            assertFalse(admitted(c, "Tell me a fun fact about owls"))
        }

    @Test fun `can't run here - a tool intent still works`() =
        runTest {
            // ModelState.Unavailable keeps the readiness at NOT_READY (the backend stays on its no-fallback stub).
            val c = controller()
            assertTrue(admitted(c, "set an alarm for 7 am"))
            c.send("set an alarm for 7 am")
            assertTrue(c.state.value.pending is PendingAction.Confirm)
            c.respondToConfirmation(accept = true)
            assertEquals(1, alarm.calls.size)
            assertEquals(0, echo.calls)
            assertFalse(admitted(c, "how are you?"))
        }

    @Test fun `a command missing a detail asks for the whole command in one message, never the model`() =
        runTest {
            val c = controller()
            val text = "remind me to call mum"
            assertTrue(parser.parse(text) is Intent.NeedsDetail)
            assertTrue(admitted(c, text))
            val reply = c.send(text)
            assertTrue(reply, reply.contains("Please send it all in one message"))
            assertEquals(0, echo.calls)
        }

    @Test fun `a bare delete a note asks which note with the one-message example, never the model`() =
        runTest {
            val c = controller()
            val text = "delete a note"
            assertTrue(parser.parse(text) is Intent.NeedsDetail)
            val reply = c.send(text)
            val asked = "Sure. Which note should I delete? Please send it all in one message, like \"delete the groceries note\"."
            assertTrue(reply, reply.contains(asked))
            assertEquals(0, echo.calls)
        }

    @Test fun `every one-message example the companion suggests parses as a complete command`() {
        val lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US)
        val examples = lines.wholeCommandExamples()
        assertTrue(examples.isNotEmpty())
        examples.forEach { (tool, example) ->
            val intent = parser.parse(example)
            assertTrue("$tool: \"$example\" -> $intent", intent is Intent.Tool)
        }
    }

    @Test fun `model ready - commands and chat both go through`() =
        runTest {
            val c = controller()
            assertTrue(admitted(c, "hi", ChatReadiness.LOCAL_MODEL))
            assertTrue(admitted(c, "remind me at 5 to call mum", ChatReadiness.LOCAL_MODEL))
            assertTrue(ChatReadiness.NOT_READY.admits(crisis = true))
        }
}
