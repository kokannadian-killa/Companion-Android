package com.kokannadian.companion.chat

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

/**
 * Display hook for ToolCopy: tool result lines and approval-card summaries can be shown in the
 * phone's language while the model-facing tool_call / tool result / assistant history stays English
 * and byte-identical to the tools' own text.
 */
class ChatToolCopyDisplayTest {
    private class FakeTool(
        override val name: String,
        override val requiresConfirmation: Boolean = false,
        var result: ToolResult = ToolResult.success("Deleted the note."),
        var summary: String = "delete the mailbox-key note",
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{"text":{"type":"string"}}}"""
        val calls = mutableListOf<String>()

        override fun approvalSummary(argsJson: String) = summary

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return result
        }
    }

    private class SilentBackend : LlmBackend {
        override val id = "fake"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply = LlmReply("Hey you!")
    }

    private val delete =
        FakeTool(
            ToolNames.DELETE_NOTE,
            requiresConfirmation = false,
            result = ToolResult.success("Deleted the note."),
        )
    private val cancel =
        FakeTool(
            ToolNames.CANCEL_REMINDER,
            requiresConfirmation = true,
            result = ToolResult.success("Cancelled the reminder."),
            summary = "cancel the ferns reminder",
        )

    private fun controller() =
        ChatController(
            tools = ToolRegistry(listOf(delete, cancel)),
            backend = SilentBackend(),
            safety = KeywordReplySafety(),
            systemPrompt = "test persona",
            streamChunkDelayMs = 0,
            reactionMs = 0,
            toolResultDisplay = { r -> "FR:${r.message}" },
            approvalSummaryDisplay = { req -> "FR:${req.summary}" },
        )

    @Test
    fun `tool result bubble localizes but history and tool records stay English`() =
        runTest {
            val c = controller()
            val reply = c.send("delete the note with the mailbox key")
            assertTrue("parser should have dispatched delete_note", delete.calls.isNotEmpty())
            assertEquals("FR:Deleted the note.", reply)
            assertEquals(
                "FR:Deleted the note.",
                c.state.value.messages
                    .last { !it.fromUser }
                    .text,
            )
            val tool = c.history.single { it.role == ChatMessage.Role.TOOL }
            assertTrue(tool.content, tool.content.contains("\"message\":\"Deleted the note.\""))
            assertFalse(tool.content, tool.content.contains("FR:"))
            assertTrue(
                c.history.any {
                    it.role == ChatMessage.Role.ASSISTANT && it.content == "Deleted the note."
                },
            )
            assertFalse(c.history.any { it.content.contains("FR:") })
        }

    @Test
    fun `approval card summary localizes but prompt and history stay English`() =
        runTest {
            val c = controller()
            val ask = c.send("cancel my reminder to water the ferns")
            val pending = c.state.value.pending as PendingAction.Confirm
            assertTrue(pending.prompt, pending.prompt.contains("cancel the ferns reminder"))
            assertFalse(pending.prompt, pending.prompt.contains("FR:"))
            assertTrue(pending.displayPrompt, pending.displayPrompt.contains("FR:cancel the ferns reminder"))
            assertEquals(ask, pending.displayPrompt)
            assertTrue(
                c.history.any {
                    it.role == ChatMessage.Role.ASSISTANT && it.content == pending.prompt
                },
            )
            assertFalse(c.history.any { it.content.contains("FR:") })
            val bubbles =
                c.state.value.messages
                    .filter { !it.fromUser && !it.note }
            assertTrue(bubbles.none { it.text == pending.displayPrompt || it.text == pending.prompt })
            assertTrue(cancel.calls.isEmpty())
        }
}
