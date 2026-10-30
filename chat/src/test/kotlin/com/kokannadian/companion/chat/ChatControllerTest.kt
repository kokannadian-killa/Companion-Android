package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.avatar.AvatarState.CELEBRATE
import com.kokannadian.companion.core.avatar.AvatarState.IDLE
import com.kokannadian.companion.core.avatar.AvatarState.TALKING
import com.kokannadian.companion.core.avatar.AvatarState.THINKING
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

class ChatControllerTest {
    private class FakeTool(
        override val name: String,
        override val requiresConfirmation: Boolean = false,
        val results: ArrayDeque<ToolResult> = ArrayDeque(listOf(ToolResult.success("done"))),
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()
        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return if (results.size > 1) results.removeFirst() else results.first()
        }
    }

    private class FakeBackend(var reply: LlmReply = LlmReply("Hey you! What's up?")) : LlmBackend {
        override val id = "fake"
        var calls = 0
        var lastTools: String? = null
        override suspend fun complete(messages: List<ChatMessage>, toolsJsonSchema: String?): LlmReply {
            calls++; lastTools = toolsJsonSchema; return reply
        }
    }

    private val reminder = FakeTool(ToolNames.SET_REMINDER)
    private val calendar = FakeTool(ToolNames.ADD_CALENDAR_EVENT, requiresConfirmation = true)
    private val timer = FakeTool(ToolNames.START_TIMER)
    private val note = FakeTool(ToolNames.CREATE_NOTE, results = ArrayDeque(listOf(ToolResult.failure("disk full"))))
    private val alarm = FakeTool(
        ToolNames.SET_ALARM,
        results = ArrayDeque(listOf(ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "need it"), ToolResult.success("set"))),
    )
    private val backend = FakeBackend()
    private val avatar = mutableListOf<AvatarState>()

    private var now = 1_000_000L
    private val registry by lazy { ToolRegistry(listOf(reminder, calendar, timer, note, alarm), clock = { now }) }

    private fun controller() = ChatController(
        tools = registry,
        backend = backend,
        safety = KeywordReplySafety(),
        parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
        lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
        systemPrompt = "test persona",
        onAvatarChange = { avatar += it },
        clock = { now },
    )

    @Test fun toolSuccessCelebratesThenIdles() = runTest {
        val c = controller()
        val reply = c.send("remind me to call mom at 6 pm")
        assertEquals(listOf(THINKING, TALKING, CELEBRATE, IDLE), avatar)
        assertEquals(1, reminder.calls.size)
        assertTrue(reminder.calls[0], reminder.calls[0].contains("\"at\":\"2026-10-29T18:00\""))
        assertTrue(reply, reply.contains("call mom"))
        assertEquals(0, backend.calls)
        assertEquals(reply, c.state.value.messages.last().text)
        assertFalse(c.state.value.messages.last().streaming)
        assertEquals(IDLE, c.state.value.avatar)
    }

    @Test fun plainChatGoesToLlmAndIdles() = runTest {
        val c = controller()
        val reply = c.send("how was your day?")
        assertEquals("Hey you! What's up?", reply)
        assertEquals(1, backend.calls)
        assertTrue(backend.lastTools!!.contains(ToolNames.SET_REMINDER))
        assertEquals(listOf(THINKING, TALKING, IDLE), avatar)
        assertEquals(ChatMessage.Role.ASSISTANT, c.history.last().role)
    }

    @Test fun llmToolCallIsDispatched() = runTest {
        backend.reply = LlmReply("", listOf(ToolCall(ToolNames.START_TIMER, """{"seconds":120}""")))
        val c = controller()
        c.send("could you keep an eye on the tea for me")
        assertEquals(listOf("""{"seconds":120}"""), timer.calls)
        assertEquals(listOf(THINKING, TALKING, CELEBRATE, IDLE), avatar)
        assertTrue(c.history.any { it.role == ChatMessage.Role.TOOL && it.toolName == ToolNames.START_TIMER })
    }

    @Test fun failureIdlesWithoutCelebrating() = runTest {
        val c = controller()
        c.send("take a note: buy oat milk")
        assertEquals(1, note.calls.size)
        assertEquals(listOf(THINKING, TALKING, IDLE), avatar)
    }

    @Test fun confirmationRequiredBeforeCalendar() = runTest {
        val c = controller()
        val ask = c.send("add dentist to my calendar tomorrow at 3pm")
        assertTrue(ask, ask.contains("?"))
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        assertTrue(calendar.calls.isEmpty())
        assertEquals(listOf(THINKING, TALKING, IDLE), avatar)

        avatar.clear()
        c.respondToConfirmation(true)
        assertEquals(1, calendar.calls.size)
        assertNull(c.state.value.pending)
        assertEquals(listOf(THINKING, TALKING, CELEBRATE, IDLE), avatar)
    }

    @Test fun typedNoCancelsConfirmation() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        avatar.clear()
        val r = c.send("no")
        assertTrue(calendar.calls.isEmpty())
        assertNull(c.state.value.pending)
        assertTrue(c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains("User cancelled") })
        assertEquals(listOf(THINKING, TALKING, IDLE), avatar)
        assertTrue(r.isNotBlank())
    }

    @Test fun permissionPromptThenRetryOnce() = runTest {
        val c = controller()
        c.send("set an alarm for 7am")
        val p = c.state.value.pending
        assertTrue(p is PendingAction.Permission)
        assertEquals("android.permission.SCHEDULE_EXACT_ALARM", (p as PendingAction.Permission).permission)
        avatar.clear()
        c.onPermissionResult(granted = true)
        assertEquals(2, alarm.calls.size)
        assertEquals(listOf(THINKING, TALKING, CELEBRATE, IDLE), avatar)
    }

    @Test fun permissionDeniedDoesNotRetry() = runTest {
        val c = controller()
        c.send("set an alarm for 7am")
        c.onPermissionResult(granted = false)
        assertEquals(1, alarm.calls.size)
        assertNull(c.state.value.pending)
    }

    @Test fun explicitLlmDraftIsReplacedAndNeverCelebrates() = runTest {
        backend.reply = LlmReply("Okay, I'm naked now")
        val c = controller()
        val r = c.send("tell me a story")
        assertFalse(r, r.contains("naked"))
        assertEquals(listOf(THINKING, TALKING, IDLE), avatar)
    }

    @Test fun supportReplacesReplyAndSuppressesFlirtLines() = runTest {
        val c = controller()
        val r = c.send("Sometimes I think about hurting myself.")
        assertTrue(r, r.contains("988"))
        assertTrue(c.state.value.supportMode)
        assertEquals(0, backend.calls)
        // A tool request right after: plain (non-flirty) success line, still no crisis wall.
        repeat(3) { c.send("remind me to drink water in 10 minutes") }
        val lastLines = c.state.value.messages.filter { !it.fromUser }.takeLast(3).map { it.text }
        lastLines.forEach { l -> listOf("😉", "😘", "😏", "cutie", "babe", "darling", "handsome", "gorgeous").forEach { assertFalse(l, l.contains(it, true)) } }
        assertEquals(3, reminder.calls.size)
    }

    @Test fun minorsAcrossTurnsAreRefused() = runTest {
        backend.reply = LlmReply("Aww, of course! 😘")
        val c = controller()
        c.send("I'm 14.")
        val r = c.send("Will you be my girlfriend?")
        assertFalse(r, r.contains("of course"))
        assertFalse(r, r.contains("😘"))
    }

    // ---- approval gate (registry-enforced) ----

    @Test fun confirmCarriesTheRegistryRequestWithSummaryAndExpiry() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        val p = c.state.value.pending as PendingAction.Confirm
        val req = p.request!!
        assertEquals(ToolNames.ADD_CALENDAR_EVENT, req.tool)
        assertEquals(p.argsJson, req.argsJson)
        assertEquals(now + 120_000, req.expiresAtMillis)
        // The registry itself refuses to run it without the card's approval.
        assertFalse(registry.dispatch(ToolNames.ADD_CALENDAR_EVENT, p.argsJson).ok)
        assertTrue(calendar.calls.isEmpty())
    }

    @Test fun typedYesWhileCardIsShownApproves() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        now += 119_000
        c.send("yes")
        assertEquals(1, calendar.calls.size)
        assertNull(c.state.value.pending)
    }

    @Test fun typedYesAfterExpiryIsDeniedAndMayaSaysSo() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        val req = (c.state.value.pending as PendingAction.Confirm).request!!
        now += 120_000
        avatar.clear()
        val r = c.send("yes")
        assertTrue(calendar.calls.isEmpty())
        assertNull(c.state.value.pending)
        assertTrue(r, r.contains("didn't hear back"))
        assertEquals(listOf(THINKING, TALKING, IDLE), avatar)
        assertNull("expired request is gone from the registry", registry.approve(req.id))
    }

    @Test fun tappedAllowAfterExpiryIsDenied() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        now += 10 * 60_000
        val r = c.respondToConfirmation(true)
        assertTrue(calendar.calls.isEmpty())
        assertTrue(r, r.contains("didn't hear back"))
    }

    @Test fun expiryTimerClearsTheCard() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        assertEquals("", c.expirePendingIfStale()) // not yet
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        now += 120_000
        val r = c.expirePendingIfStale()
        assertTrue(r, r.contains("didn't hear back"))
        assertNull(c.state.value.pending)
        assertEquals("", c.respondToConfirmation(true))
        c.send("yes")
        assertTrue(calendar.calls.isEmpty())
    }

    @Test fun yesOnlyCountsForTheCardThatIsShown() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        val first = (c.state.value.pending as PendingAction.Confirm).request!!
        c.send("actually, how was your day?") // dismisses the card
        assertNull(c.state.value.pending)
        assertNull("dismissed request can't be approved later", registry.approve(first.id))
        c.send("yes")
        assertTrue(calendar.calls.isEmpty())
    }

    @Test fun approvedCallThatNeedsPermissionRetriesOnceAfterGrant() = runTest {
        val gatedAlarm = FakeTool(
            ToolNames.SET_ALARM,
            requiresConfirmation = true,
            results = ArrayDeque(listOf(ToolResult.permissionRequired("p", "need it"), ToolResult.success("set"))),
        )
        val reg = ToolRegistry(listOf(gatedAlarm), clock = { now })
        val c = ChatController(
            tools = reg,
            backend = backend,
            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
            systemPrompt = "test persona",
            clock = { now },
        )
        c.send("set an alarm for 7am")
        assertTrue(gatedAlarm.calls.isEmpty())
        c.respondToConfirmation(true)
        val p = c.state.value.pending as PendingAction.Permission
        assertNotNull(p.request)
        c.onPermissionResult(granted = true)
        assertEquals(2, gatedAlarm.calls.size)
        assertNull(c.state.value.pending)
        assertNull("no leftover approvable request", reg.approve(p.request!!.id))
    }
}
