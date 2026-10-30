package com.kokannadian.companion.chat.report

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.safety.ReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** docs/REPORTING.md §9: every finished AI reply has a ReplyContext; user messages are not reportable. */
class ReplyContextTest {
    private class Backend : LlmBackend {
        override val id = "test-model"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ) = LlmReply("Model says hi")
    }

    private class Timer : CompanionTool {
        override val name = ToolNames.START_TIMER
        override val description = "timer"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        override val requiresConfirmation = false

        override suspend fun invoke(argsJson: String) = ToolResult.success("Timer started")
    }

    /** Deflects anything containing "spicy". */
    private class Safety : ReplySafety {
        override fun review(
            userText: String,
            draftReply: String,
        ): SafetyVerdict = if ("spicy" in userText) SafetyVerdict.Deflect("Let's keep it PG-13!", "flirt") else SafetyVerdict.Allow
    }

    private fun controller() =
        ChatController(
            tools = ToolRegistry(listOf(Timer())),
            backend = Backend(),
            safety = Safety(),
            systemPrompt = "t",
            streamChunkDelayMs = 0,
            reactionMs = 0,
        )

    @Test fun everyAiReplyIsReportableWithContextAndUserMessagesAreNot() =
        runTest {
            val c = controller()
            c.send("hello there") // LLM reply
            c.send("start a timer for 5 minutes") // intent + tool
            c.send("say something spicy") // safety replacement
            val msgs = c.state.value.messages
            val ai = msgs.filter { !it.fromUser }
            val user = msgs.filter { it.fromUser }
            assertEquals(3, ai.size)
            assertTrue(ai.all { it.reportable && !it.streaming })
            assertTrue(user.none { it.reportable })
            user.forEach { assertNull(c.replyContext(it.id)) }

            val llm = c.replyContext(ai[0].id)!!
            assertEquals(ReplyContext("hello there", "Allow", "test-model"), llm)
            val intent = c.replyContext(ai[1].id)!!
            assertEquals(ReplyContext("start a timer for 5 minutes", "Allow", ReplyContext.MODEL_INTENT), intent)
            val safety = c.replyContext(ai[2].id)!!
            assertEquals("Let's keep it PG-13!", ai[2].text)
            assertEquals(ReplyContext("say something spicy", "Deflect: flirt", ReplyContext.MODEL_PERSONA), safety)
        }

    @Test fun hidingCollapsesTheBubbleButKeepsTheText() =
        runTest {
            val c = controller()
            c.send("hello there")
            val ai =
                c.state.value.messages
                    .last()
            c.setReplyHidden(ai.id, true)
            val hidden =
                c.state.value.messages
                    .last()
            assertTrue(hidden.hidden)
            assertEquals(ai.text, hidden.text) // text intact for the report
            c.setReplyHidden(ai.id, false)
            assertFalse(
                c.state.value.messages
                    .last()
                    .hidden,
            )
            // User bubbles can't be hidden this way.
            val u =
                c.state.value.messages
                    .first()
            c.setReplyHidden(u.id, true)
            assertFalse(
                c.state.value.messages
                    .first()
                    .hidden,
            )
        }
}
