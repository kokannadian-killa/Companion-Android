package com.kokannadian.companion.actions

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.reminders.ToolCopy
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.permissions.CompanionPermission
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
import java.util.ArrayDeque
import java.util.Locale

/**
 * RC1: the Reminders channel-off / still-off chat card shows ToolCopy in the phone's language, while
 * [PendingAction.prompt], the assistant history and the recorded tool result stay English.
 * [ModelFacingTextGoldenTest] is untouched. English display text stays the PersonaLines wording.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatChannelOffCopyDisplayTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale): Resources =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val frCa = res(Locale.CANADA_FRENCH)
    private val frFr = res(Locale.FRANCE)
    private var saved: Locale = Locale.getDefault()

    @Before
    fun pinLocale() {
        saved = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreLocale() = Locale.setDefault(saved)

    private class FakeTool(
        vararg results: ToolResult,
    ) : CompanionTool {
        override val name = ToolNames.SET_REMINDER
        override val description = "fake set_reminder"
        override val parametersJsonSchema = """{"type":"object","properties":{"text":{"type":"string"},"in_minutes":{"type":"integer"}}}"""
        override val requiresConfirmation = true
        private val queue = ArrayDeque(results.toList())
        val calls = mutableListOf<String>()

        override fun approvalSummary(argsJson: String) = "set a reminder to call mom"

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return queue.removeFirst()
        }
    }

    private class SilentBackend : LlmBackend {
        override val id = "fake"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply = LlmReply("Hey you!")
    }

    private val channelOff =
        ToolResult(
            ok = false,
            message = PersonaLines.REMINDERS_CHANNEL_OFF,
            data = """{"error":"reminders_channel_disabled"}""",
            needsPermission = CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS,
        )
    private val notificationsOff =
        ToolResult.permissionRequired(CompanionPermission.NOTIFICATION_SETTINGS, "off")

    private val channelOffFr =
        "Les rappels sont désactivés. Touche Ouvrir les paramètres et active Rappels. " +
            "Si tu reviens d'ici deux minutes après avoir autorisé, je le crée. Sinon, redemande-moi."
    private val channelStillOffFr =
        "Les notifications sont activées maintenant, mais Rappels est toujours désactivé, donc je ne l'ai pas créé. " +
            "Touche Ouvrir les paramètres et active Rappels."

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
            approvalSummaryDisplay = { req -> ToolCopy.summary(resources, req) },
            permissionPromptDisplay = { permission, stillOff ->
                if (permission == CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS) {
                    ToolCopy.remindersChannelPrompt(resources, stillOff)
                } else {
                    null
                }
            },
        )
    }

    private fun assertEnglishUnchanged() {
        assertEquals(PersonaLines.REMINDERS_CHANNEL_OFF, ToolCopy.remindersChannelPrompt(en, stillOff = false))
        assertEquals(PersonaLines.REMINDERS_CHANNEL_STILL_OFF, ToolCopy.remindersChannelPrompt(en, stillOff = true))
    }

    private fun assertHistoryStaysEnglish(
        c: ChatController,
        prompt: String,
        forbidden: List<String>,
    ) {
        assertTrue(
            c.history.any { it.role == ChatMessage.Role.ASSISTANT && it.content == prompt },
        )
        for (line in c.history) {
            for (bit in forbidden) {
                assertFalse("${line.role}: ${line.content}", line.content.contains(bit))
            }
        }
        val bubbles =
            c.state.value.messages
                .filter { !it.fromUser && !it.note }
        assertTrue(
            bubbles.none {
                it.text ==
                    c.state.value.pending
                        ?.displayPrompt ||
                    it.text == prompt
            },
        )
    }

    @Test
    fun `channel-off card is French on a French phone and English is unchanged`() =
        runTest {
            assertEnglishUnchanged()
            for (resources in listOf(frCa, frFr)) {
                val expected = ToolCopy.remindersChannelPrompt(resources, stillOff = false)
                assertEquals(channelOffFr, expected)
                val tool = FakeTool(channelOff)
                val c = chat(tool, resources)
                c.send("remind me to call mom in 10 minutes")
                val visible = c.respondToConfirmation(true)
                val pending = c.state.value.pending as PendingAction.Permission
                assertEquals(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, pending.permission)
                assertEquals(PersonaLines.REMINDERS_CHANNEL_OFF, pending.prompt)
                assertEquals(expected, pending.displayPrompt)
                assertEquals(expected, visible)
                assertFalse(pending.prompt, pending.prompt == pending.displayPrompt)
                assertHistoryStaysEnglish(
                    c,
                    pending.prompt,
                    listOf("Les rappels sont désactivés", "Ouvrir les paramètres", "redemande-moi"),
                )
            }
        }

    @Test
    fun `channel-off card stays the English PersonaLines wording on an English phone`() =
        runTest {
            assertEnglishUnchanged()
            val tool = FakeTool(channelOff)
            val c = chat(tool, en)
            c.send("remind me to call mom in 10 minutes")
            c.respondToConfirmation(true)
            val pending = c.state.value.pending as PendingAction.Permission
            assertEquals(PersonaLines.REMINDERS_CHANNEL_OFF, pending.prompt)
            assertEquals(PersonaLines.REMINDERS_CHANNEL_OFF, pending.displayPrompt)
            assertHistoryStaysEnglish(c, pending.prompt, listOf("Les rappels", "Ouvrir les paramètres"))
        }

    @Test
    fun `still-off card is French on a French phone and English is unchanged`() =
        runTest {
            assertEnglishUnchanged()
            for (resources in listOf(frCa, frFr)) {
                val expected = ToolCopy.remindersChannelPrompt(resources, stillOff = true)
                assertEquals(channelStillOffFr, expected)
                val tool = FakeTool(notificationsOff, channelOff)
                val c = chat(tool, resources)
                c.send("remind me to call mom in 10 minutes")
                c.respondToConfirmation(true)
                val visible = c.onPermissionResult(granted = false, backFromSettings = true)
                val pending = c.state.value.pending as PendingAction.Permission
                assertEquals(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, pending.permission)
                assertEquals(PersonaLines.REMINDERS_CHANNEL_STILL_OFF, pending.prompt)
                assertEquals(expected, pending.displayPrompt)
                assertEquals(expected, visible)
                assertFalse(pending.prompt, pending.prompt == pending.displayPrompt)
                assertHistoryStaysEnglish(
                    c,
                    pending.prompt,
                    listOf("Les notifications sont activées maintenant", "toujours désactivé", "Ouvrir les paramètres"),
                )
            }
        }

    @Test
    fun `still-off card stays the English PersonaLines wording on an English phone`() =
        runTest {
            assertEnglishUnchanged()
            val tool = FakeTool(notificationsOff, channelOff)
            val c = chat(tool, en)
            c.send("remind me to call mom in 10 minutes")
            c.respondToConfirmation(true)
            c.onPermissionResult(granted = false, backFromSettings = true)
            val pending = c.state.value.pending as PendingAction.Permission
            assertEquals(PersonaLines.REMINDERS_CHANNEL_STILL_OFF, pending.prompt)
            assertEquals(PersonaLines.REMINDERS_CHANNEL_STILL_OFF, pending.displayPrompt)
            assertHistoryStaysEnglish(c, pending.prompt, listOf("Les notifications sont activées", "Ouvrir les paramètres"))
        }
}
