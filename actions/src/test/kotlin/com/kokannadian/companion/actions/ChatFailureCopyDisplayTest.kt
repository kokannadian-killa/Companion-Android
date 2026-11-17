package com.kokannadian.companion.actions

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.reminders.ToolCopy
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Tool failures in chat: the bubble shows [ToolCopy.result] in the phone's language, while the
 * assistant history and the recorded tool result stay English (the persona failure line and the
 * tool's [ToolResult.message]). [ModelFacingTextGoldenTest] is untouched.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatFailureCopyDisplayTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale): Resources =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val fr = res(Locale.CANADA_FRENCH)
    private var saved: Locale = Locale.getDefault()

    @Before
    fun pinLocale() {
        saved = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreLocale() = Locale.setDefault(saved)

    private class FakeTool(
        override val name: String,
        override val requiresConfirmation: Boolean = false,
        var result: ToolResult,
        var summary: String = name,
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

    private val englishMessage = "Something went wrong. Please try again."
    private val failedNote =
        ToolResult(
            ok = false,
            message = englishMessage,
            display = ToolText.Line(Fixed.GENERIC_FAILED),
        )

    private fun TestScope.chat(
        tool: FakeTool,
        resources: Resources,
    ): ChatController {
        val clock = { testScheduler.currentTime }
        return ChatController(
            tools = ToolRegistry(listOf(tool), clock = clock, autoApprove = InMemoryAutoApproveStore(), expiryScope = backgroundScope),
            backend = SilentBackend(),
            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
            systemPrompt = "test persona",
            streamChunkDelayMs = 0,
            reactionMs = 0,
            clock = clock,
            expiryScope = backgroundScope,
            toolResultDisplay = { r -> ToolCopy.result(resources, r) },
        )
    }

    private fun assertEnglishHistory(
        c: ChatController,
        toolName: String,
        message: String,
        variant: Int,
    ) {
        val recorded = c.history.last { it.role == ChatMessage.Role.ASSISTANT }.content
        assertEquals(PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US).failure(toolName, message, variant), recorded)
        val tool = c.history.last { it.role == ChatMessage.Role.TOOL }
        assertTrue(tool.content, tool.content.contains("\"message\":\"$message\""))
        assertFalse(tool.content, tool.content.contains("Un problème"))
        assertFalse(recorded, recorded.contains("Un problème"))
        assertFalse(recorded, recorded.contains("Réessaie"))
        assertFalse(c.history.any { it.content.contains("Un problème") || it.content.contains("Réessaie") })
    }

    @Test
    fun frenchFailureBubbleUsesToolCopyAndHistoryStaysEnglish() =
        runTest {
            val tool = FakeTool(ToolNames.CREATE_NOTE, result = failedNote)
            val c = chat(tool, fr)
            val reply = c.send("take a note: buy oat milk")
            assertTrue("parser should have dispatched create_note", tool.calls.isNotEmpty())
            val expected = ToolCopy.result(fr, failedNote)
            assertEquals(fr.getString(R.string.actions_tool_generic_failed), expected)
            assertEquals(expected, reply)
            assertEquals(
                expected,
                c.state.value.messages
                    .last { !it.fromUser }
                    .text,
            )
            assertFalse(reply, reply.contains(englishMessage))
            assertFalse(reply, reply.contains("Hmm, I couldn't"))
            assertEnglishHistory(c, ToolNames.CREATE_NOTE, englishMessage, 0)
        }

    @Test
    fun englishFailureBubbleUsesToolCopyAndHistoryStaysThePersonaLine() =
        runTest {
            val tool = FakeTool(ToolNames.CREATE_NOTE, result = failedNote)
            val c = chat(tool, en)
            val reply = c.send("take a note: buy oat milk")
            assertEquals(ToolCopy.result(en, failedNote), reply)
            assertEquals(englishMessage, reply)
            assertEnglishHistory(c, ToolNames.CREATE_NOTE, englishMessage, 0)
        }

    @Test
    fun frenchFailureAfterAllowUsesToolCopyAndHistoryStaysEnglish() =
        runTest {
            val cancelMessage = "Something went wrong cancelling that reminder."
            val failedCancel =
                ToolResult(
                    ok = false,
                    message = cancelMessage,
                    display = ToolText.Line(Fixed.CANCEL_FAILED),
                )
            val tool =
                FakeTool(
                    ToolNames.CANCEL_REMINDER,
                    requiresConfirmation = true,
                    result = failedCancel,
                    summary = "cancel the ferns reminder",
                )
            val c = chat(tool, fr)
            c.send("cancel my reminder to water the ferns")
            val reply = c.respondToConfirmation(true)
            assertEquals(1, tool.calls.size)
            val expected = ToolCopy.result(fr, failedCancel)
            assertEquals(fr.getString(R.string.actions_tool_cancel_failed), expected)
            assertEquals(expected, reply)
            assertFalse(reply, reply.contains(cancelMessage))
            assertFalse(reply, reply.contains("Hmm, I couldn't"))
            val recorded = c.history.last { it.role == ChatMessage.Role.ASSISTANT }.content
            assertEquals(
                PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US).failure(ToolNames.CANCEL_REMINDER, cancelMessage, 0),
                recorded,
            )
            assertFalse(recorded, recorded.contains("Un problème"))
            val toolMsg = c.history.last { it.role == ChatMessage.Role.TOOL }
            assertTrue(toolMsg.content, toolMsg.content.contains("\"message\":\"$cancelMessage\""))
            assertFalse(c.history.any { it.content.contains("Un problème") })
        }

    @Test
    fun missingDisplayFallsBackToTheEnglishToolMessage() =
        runTest {
            val tool = FakeTool(ToolNames.CREATE_NOTE, result = ToolResult.failure("disk full"))
            val c = chat(tool, fr)
            val reply = c.send("take a note: buy oat milk")
            assertEquals("disk full", reply)
            assertEquals("disk full", ToolCopy.result(fr, ToolResult.failure("disk full")))
            assertEnglishHistory(c, ToolNames.CREATE_NOTE, "disk full", 0)
        }
}
