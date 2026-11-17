package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.avatar.AvatarState.CELEBRATE
import com.kokannadian.companion.core.avatar.AvatarState.CONCERNED
import com.kokannadian.companion.core.avatar.AvatarState.SLEEPY
import com.kokannadian.companion.core.avatar.AvatarState.WAVE
import com.kokannadian.companion.core.avatar.restingState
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
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus
import com.kokannadian.companion.core.permissions.SettingsRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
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

    private fun controller(resting: () -> AvatarState = { IDLE }) = ChatController(
        tools = registry,
        backend = backend,
        safety = KeywordReplySafety(),
        parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
        lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
        systemPrompt = "test persona",
        restingState = resting,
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

    @Test fun failureIsConcernedThenRests() = runTest {
        val c = controller()
        c.send("take a note: buy oat milk")
        assertEquals(1, note.calls.size)
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
    }

    @Test fun greetWavesThenRests() = runTest {
        val c = controller()
        c.greet()
        assertEquals(listOf(WAVE, IDLE), avatar)
    }

    @Test fun restsInWhateverRestingStateSays() = runTest {
        var resting = SLEEPY
        val c = controller(resting = { resting })
        c.send("how was your day?")
        assertEquals(listOf(THINKING, TALKING, SLEEPY), avatar)
        resting = IDLE
        c.refreshResting()
        assertEquals(IDLE, c.state.value.avatar)
        // core's real rule: night or 2+ minutes without input -> SLEEPY
        assertEquals(SLEEPY, restingState(msSinceLastInput = 0, hourOfDay = 23))
        assertEquals(IDLE, restingState(msSinceLastInput = 1_000, hourOfDay = 14))
    }

    @Test fun renameSwapsSystemPrompt() = runTest {
        val c = controller()
        c.updateSystemPrompt("You are Ava")
        assertEquals("You are Ava", c.history.first().content)
    }

    @Test fun confirmationRequiredBeforeCalendar() = runTest {
        val c = controller()
        val ask = c.send("add dentist to my calendar tomorrow at 3pm")
        assertTrue(ask, ask.contains("?"))
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        assertTrue(calendar.calls.isEmpty())
        assertEquals(listOf(THINKING, AvatarState.ASKING), avatar) // card pending: ASKING (the ask is on the card, not spoken as a bubble)

        avatar.clear()
        c.respondToConfirmation(true)
        assertEquals(1, calendar.calls.size)
        assertNull(c.state.value.pending)
        assertEquals(listOf(THINKING, TALKING, CELEBRATE, IDLE), avatar)
    }

    @Test fun typedNotNowDeniesLikeTheButton() = assertEquals(false, ChatController.yesNo("Not now."))

    @Test fun typedLaterDenies() = assertEquals(false, ChatController.yesNo("LATER"))

    @Test fun notNowAndLaterOnlyDenyAsWholePhrases() = assertNull(ChatController.yesNo("remind me later") ?: ChatController.yesNo("not now but tonight"))

    @Test fun typedNoCancelsConfirmation() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        avatar.clear()
        val r = c.send("no")
        assertTrue(calendar.calls.isEmpty())
        assertNull(c.state.value.pending)
        assertTrue(c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains("User cancelled") })
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
        assertTrue(r.isNotBlank())
    }

    // ---- approval gate: never claim an action before an ok ToolResult -----------------------

    private val approvalAlarm = FakeTool(ToolNames.SET_ALARM, requiresConfirmation = true)

    private fun gatedController(vararg extra: FakeTool) = ChatController(
        tools = ToolRegistry(listOf(approvalAlarm, *extra)),
        backend = backend,
        parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
        lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
        systemPrompt = "test persona",
        streamChunkDelayMs = 0,
        onAvatarChange = { avatar += it },
    )

    @Test fun approvalPromptAsksInMayasVoiceAndClaimsNothing() = runTest {
        val c = gatedController()
        val ask = c.send("set an alarm for 6am")
        assertTrue(approvalAlarm.calls.isEmpty())
        assertTrue(ask, ask.startsWith("Want me to set an alarm for 6:00 AM?") && ask.contains("Tap Allow"))
        assertFalse(ask, ActionClaims.claimsDone(ask))
        assertEquals(ask, (c.state.value.pending as PendingAction.Confirm).prompt)
        assertEquals(listOf(THINKING, AvatarState.ASKING), avatar) // no CELEBRATE before anything ran; ASKING while pending
    }

    // Screenshots 02/05 (#91) showed the ask twice: as a bubble and on the card. It is on the card only now.
    @Test fun approvalPromptIsOnlyOnTheCardNotAlsoABubble() = runTest {
        val c = gatedController()
        val ask = c.send("set an alarm for 6am")
        val pending = c.state.value.pending as PendingAction.Confirm
        assertEquals(ask, pending.prompt)
        val bubbles = c.state.value.messages.filter { !it.fromUser && !it.note && !it.hidden }
        assertTrue(bubbles.toString(), bubbles.none { it.text == pending.prompt })
        // Still in the model's history, so the next turn knows what was asked.
        assertTrue(c.history.any { it.role == ChatMessage.Role.ASSISTANT && it.content == pending.prompt })
    }

    @Test fun typedYesStillAnswersTheCardWhileItIsShown() = runTest {
        val c = gatedController()
        c.send("set an alarm for 6am")
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        val done = c.send("yes")
        assertEquals(1, approvalAlarm.calls.size)
        assertNull(c.state.value.pending)
        assertTrue(done, ActionClaims.claimsDone(done))
        // The result is a normal bubble.
        assertTrue(c.state.value.messages.any { !it.fromUser && it.text == done })
    }

    @Test fun calendarConfirmIsOnTheCardOnly() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        val prompt = (c.state.value.pending as PendingAction.Confirm).prompt
        assertTrue(c.state.value.messages.none { !it.fromUser && it.text == prompt })
        c.send("yes")
        assertEquals(1, calendar.calls.size)
    }

    @Test fun allowThenOkIsTheOnlyPathToADoneLine() = runTest {
        val c = gatedController()
        c.send("set an alarm for 6am")
        val done = c.respondToConfirmation(accept = true)
        assertEquals(1, approvalAlarm.calls.size)
        assertTrue(done, ActionClaims.claimsDone(done))
        assertTrue(done, done.contains("6:00 AM"))
    }

    @Test fun allowThenFailureNeverSaysItHappened() = runTest {
        val broken = FakeTool(ToolNames.SET_ALARM, requiresConfirmation = true, results = ArrayDeque(listOf(ToolResult.failure("clock app missing"))))
        val c = ChatController(
            tools = ToolRegistry(listOf(broken)), backend = backend,
            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
            systemPrompt = "p", streamChunkDelayMs = 0, onAvatarChange = { avatar += it },
        )
        c.send("set an alarm for 6am")
        avatar.clear()
        val r = c.respondToConfirmation(accept = true)
        assertEquals(1, broken.calls.size)
        assertFalse(r, ActionClaims.claimsDone(r))
        // Bubble and return value are the tool's own message (or ToolCopy, when the app wires it).
        assertEquals("clock app missing", r)
        val recorded = c.history.last { it.role == ChatMessage.Role.ASSISTANT }.content
        assertTrue(recorded, recorded.contains("couldn't") || recorded.contains("wasn't able"))
        assertTrue(recorded, recorded.contains("clock app missing"))
        assertFalse(recorded, ActionClaims.claimsDone(recorded))
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
    }

    @Test fun denyIsGentleAndRunsNothing() = runTest {
        val c = gatedController()
        c.send("set an alarm for 6am")
        avatar.clear()
        val r = c.respondToConfirmation(accept = false)
        assertTrue(approvalAlarm.calls.isEmpty())
        assertFalse(r, ActionClaims.claimsDone(r))
        listOf("sad", "hurt", "disappoint", "sure?", "really", "upset", "miss").forEach { assertFalse("$r has $it", r.contains(it, ignoreCase = true)) }
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
        assertTrue(c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains("User cancelled") })
    }

    @Test fun typedAllowAndDenyAnswerTheCard() = runTest {
        val c = gatedController()
        c.send("set an alarm for 6am")
        c.send("deny")
        assertTrue(approvalAlarm.calls.isEmpty())
        c.send("set an alarm for 6am")
        c.send("Allow")
        assertEquals(1, approvalAlarm.calls.size)
    }

    @Test fun llmClaimWithoutToolResultIsReplaced() = runTest {
        backend.reply = LlmReply("Done! I've set your alarm for 6 AM.")
        val c = gatedController()
        val r = c.send("can you sort out my morning")
        assertTrue(approvalAlarm.calls.isEmpty())
        assertFalse(r, ActionClaims.claimsDone(r))
        assertTrue(r, r.contains("haven't") || r.contains("Nothing's been changed"))
        assertEquals(listOf(THINKING, TALKING, IDLE), avatar)
        assertFalse(c.history.last().content.contains("I've set"))
    }

    @Test fun llmToolCallStillNeedsApprovalBeforeAnyClaim() = runTest {
        backend.reply = LlmReply("Alarm set!", listOf(ToolCall(ToolNames.SET_ALARM, """{"hour":6,"minute":0}""")))
        val c = gatedController()
        val r = c.send("wake me early tomorrow")
        assertTrue(approvalAlarm.calls.isEmpty())
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        assertFalse(r, ActionClaims.claimsDone(r))
    }

    @Test fun unknownToolWithSuccessProseIsAnHonestFailure() = runTest {
        backend.reply = LlmReply("Reminder set!", listOf(ToolCall("set_reminders_now", "{}")))
        val c = controller()
        val r = c.send("could you sort that out for me")
        assertTrue(reminder.calls.isEmpty())
        assertFalse(r, ActionClaims.claimsDone(r))
        assertFalse(r, r.contains("Reminder set"))
        assertTrue(r, r.contains("didn't work") || r.contains("nothing happened"))
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
        assertTrue(c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains("Unknown tool: set_reminders_now") })
    }

    @Test fun malformedToolCallWithSuccessProseIsAnHonestFailure() = runTest {
        backend.reply = LlmReply("Done! I've added Dentist to your calendar.", listOf(ToolCall(com.kokannadian.companion.chat.llm.ToolCallParser.INVALID_CALL, "{}")))
        val c = controller()
        val r = c.send("could you sort that out for me")
        assertTrue(calendar.calls.isEmpty())
        assertFalse(r, r.contains("Dentist"))
        assertFalse(r, ActionClaims.claimsDone(r))
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
    }

    @Test fun knownToolCallProseIsNeverShownOnlyTheResultLine() = runTest {
        backend.reply = LlmReply("Haha I already did it, trust me!", listOf(ToolCall(ToolNames.CREATE_NOTE, """{"title":"x","body":"y"}""")))
        val c = controller() // note tool fails with "disk full"
        val r = c.send("jot something down")
        assertEquals(1, note.calls.size)
        assertFalse(r, r.contains("already did"))
        assertTrue(r, r.contains("disk full"))
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
    }

    @Test fun throwingToolIsAFailureNotACelebration() = runTest {
        val boom = object : CompanionTool {
            override val name = ToolNames.START_TIMER
            override val requiresConfirmation = false
            override val description = "boom"
            override val parametersJsonSchema = """{"type":"object","properties":{}}"""
            override suspend fun invoke(argsJson: String): ToolResult = throw IllegalStateException("nope")
        }
        val c = ChatController(
            tools = ToolRegistry(listOf(boom)), backend = backend,
            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
            systemPrompt = "p", onAvatarChange = { avatar += it },
        )
        val r = c.send("set a timer for 10 minutes")
        assertFalse(r, ActionClaims.claimsDone(r))
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
    }

    @Test fun sameTurnWorksWithAndWithoutRequiresConfirmation() = runTest {
        // requiresConfirmation=false (today's ActionTools for most tools): runs at once, celebrates on ok.
        val open = FakeTool(ToolNames.SET_ALARM, requiresConfirmation = false)
        val c1 = ChatController(
            tools = ToolRegistry(listOf(open)), backend = backend,
            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US), systemPrompt = "p",
        )
        assertTrue(ActionClaims.claimsDone(c1.send("set an alarm for 6am")))
        assertEquals(1, open.calls.size)
        // requiresConfirmation=true (Actions' core-approvals): asks first, runs only after Allow.
        val c2 = gatedController()
        assertFalse(ActionClaims.claimsDone(c2.send("set an alarm for 6am")))
        assertTrue(approvalAlarm.calls.isEmpty())
        assertTrue(ActionClaims.claimsDone(c2.respondToConfirmation(true)))
        assertEquals(1, approvalAlarm.calls.size)
    }

    @Test fun permissionPromptAndDenialClaimNothing() = runTest {
        val c = controller()
        val ask = c.send("set an alarm for 7am")
        assertFalse(ask, ActionClaims.claimsDone(ask))
        val no = c.onPermissionResult(granted = false)
        assertFalse(no, ActionClaims.claimsDone(no))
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

    @Test fun grantedPermissionChainsToTheNextOneThenRunsOnce() = runTest {
        val rem = FakeTool(
            ToolNames.SET_REMINDER,
            results = ArrayDeque(
                listOf(
                    ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "notifs"),
                    ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "exact"),
                    ToolResult.success("Reminder set"),
                ),
            ),
        )
        val c = ChatController(tools = ToolRegistry(listOf(rem)), backend = backend, systemPrompt = "t", reactionMs = 0)
        val ask = c.send("remind me to call mom in 10 minutes")
        assertEquals("android.permission.POST_NOTIFICATIONS", (c.state.value.pending as PendingAction.Permission).permission)
        assertFalse(ask, ActionClaims.claimsDone(ask))
        val second = c.onPermissionResult(granted = true)
        val p2 = c.state.value.pending as PendingAction.Permission
        assertEquals("android.permission.SCHEDULE_EXACT_ALARM", p2.permission)
        assertFalse(second, ActionClaims.claimsDone(second))
        val done = c.onPermissionResult(granted = true)
        assertNull(c.state.value.pending)
        assertEquals(3, rem.calls.size)
        assertTrue(done, ActionClaims.claimsDone(done))
    }

    @Test fun samePermissionAgainEndsTheChainWithoutClaiming() = runTest {
        val stuck = FakeTool(
            ToolNames.SET_ALARM,
            results = ArrayDeque(listOf(ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "need it"))),
        )
        val c = ChatController(tools = ToolRegistry(listOf(stuck)), backend = backend, systemPrompt = "t", reactionMs = 0)
        c.send("set an alarm for 7am")
        val r = c.onPermissionResult(granted = true)
        assertNull(c.state.value.pending)
        assertEquals(2, stuck.calls.size)
        assertFalse(r, ActionClaims.claimsDone(r))
    }

    @Test fun approvedCallNeedingPermissionReRunsAfterGrantWithoutSecondApproval() = runTest {
        val cal = FakeTool(
            ToolNames.ADD_CALENDAR_EVENT,
            requiresConfirmation = true,
            results = ArrayDeque(listOf(ToolResult.permissionRequired("android.permission.WRITE_CALENDAR", "cal"), ToolResult.success("added"))),
        )
        val c = ChatController(tools = ToolRegistry(listOf(cal)), backend = backend, systemPrompt = "t", reactionMs = 0)
        c.send("add dentist to my calendar tomorrow at 3pm")
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        assertTrue(cal.calls.isEmpty()) // gated: nothing ran before Allow
        c.respondToConfirmation(true)
        assertTrue(c.state.value.pending is PendingAction.Permission)
        assertEquals(1, cal.calls.size)
        c.onPermissionResult(granted = true)
        assertEquals(2, cal.calls.size)
        assertNull(c.state.value.pending)
    }

    @Test fun deniedApprovalNeverReachesPermissionOrTool() = runTest {
        val cal = FakeTool(
            ToolNames.ADD_CALENDAR_EVENT,
            requiresConfirmation = true,
            results = ArrayDeque(listOf(ToolResult.permissionRequired("android.permission.WRITE_CALENDAR", "cal"))),
        )
        val c = ChatController(tools = ToolRegistry(listOf(cal)), backend = backend, systemPrompt = "t", reactionMs = 0)
        c.send("add dentist to my calendar tomorrow at 3pm")
        c.respondToConfirmation(false)
        assertNull(c.state.value.pending)
        assertTrue(cal.calls.isEmpty())
        assertEquals("", c.onPermissionResult(granted = true))
        assertTrue(cal.calls.isEmpty())
    }

    // ---- registry approvals: read vs cancel tools, re-ask after expiry, PermissionRequester ---------------

    private class ReadTool(
        override val name: String,
        val reply: String,
    ) : CompanionTool {
        override val description = "read $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        override val requiresConfirmation = false
        val calls = mutableListOf<String>()

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success(reply)
        }
    }

    private class FakeRequester(var answer: PermissionStatus) : PermissionRequester {
        val asked = mutableListOf<CompanionPermission>()
        override fun status(permission: CompanionPermission) = PermissionStatus.UNKNOWN
        override suspend fun request(permission: CompanionPermission): PermissionStatus {
            asked += permission
            return answer
        }
    }

    @Test fun readOnlyListToolsRunWithoutACardAndReadTheirResultBack() = runTest {
        val rem = ReadTool(ToolNames.LIST_REMINDERS, "You have 1 reminder: call mom at 6 PM.")
        val notes = ReadTool(ToolNames.LIST_NOTES, "1 note: groceries.")
        val c = ChatController(tools = ToolRegistry(listOf(rem, notes)), backend = backend, systemPrompt = "t", reactionMs = 0)
        assertEquals("You have 1 reminder: call mom at 6 PM.", c.send("what are my reminders?"))
        assertNull(c.state.value.pending)
        assertEquals("1 note: groceries.", c.send("show my notes"))
        assertEquals(1, rem.calls.size)
        assertEquals(1, notes.calls.size)
        assertEquals(0, backend.calls)
    }

    @Test fun cancelReminderNeedsAllowAndOnlyThenSaysItIsCancelled() = runTest {
        val cancel = FakeTool(
            ToolNames.CANCEL_REMINDER,
            requiresConfirmation = true,
            results = ArrayDeque(listOf(ToolResult.success("Cancelled your reminder \"dentist\"."))),
        )
        val c = ChatController(tools = ToolRegistry(listOf(cancel)), backend = backend, systemPrompt = "t", reactionMs = 0)
        val ask = c.send("cancel the dentist reminder")
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        assertTrue(ask, ask.contains("Tap Allow"))
        assertTrue(cancel.calls.isEmpty())
        val done = c.respondToConfirmation(true)
        assertEquals(listOf("""{"text":"dentist"}"""), cancel.calls)
        assertTrue(done, done.contains("Cancelled"))
    }

    @Test fun expiredCardOffersToAskAgainAndYesGetsAFreshCardNotARun() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        val old = (c.state.value.pending as PendingAction.Confirm).request!!
        now += 3 * 60_000
        val late = c.respondToConfirmation(true)
        assertTrue(late, late.contains("Want me to ask again?"))
        assertTrue(calendar.calls.isEmpty())
        assertNull(c.state.value.pending)
        val again = c.send("yes")
        val fresh = (c.state.value.pending as PendingAction.Confirm).request!!
        assertTrue(again, again.contains("Tap Allow"))
        assertTrue(fresh.id != old.id)
        assertTrue(calendar.calls.isEmpty()) // the "yes" only re-asked
        c.respondToConfirmation(true)
        assertEquals(1, calendar.calls.size)
    }

    @Test fun expiredOfferDeclinedRunsNothing() = runTest {
        val c = controller()
        c.send("add dentist to my calendar tomorrow at 3pm")
        now += 3 * 60_000
        c.send("yes") // too late
        val no = c.send("no")
        assertNull(c.state.value.pending)
        assertTrue(calendar.calls.isEmpty())
        assertFalse(no, ActionClaims.claimsDone(no))
    }

    @Test fun permissionRequesterGrantReDispatchesWithAFreshApproval() = runTest {
        val cal = FakeTool(
            ToolNames.ADD_CALENDAR_EVENT,
            requiresConfirmation = true,
            results = ArrayDeque(listOf(ToolResult.permissionRequired("android.permission.WRITE_CALENDAR", "cal"), ToolResult.success("added"))),
        )
        val req = FakeRequester(PermissionStatus.GRANTED)
        val reg = ToolRegistry(listOf(cal), clock = { now })
        val c = ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now }, permissionRequester = req)
        assertTrue(c.hasPermissionRequester)
        c.send("add dentist to my calendar tomorrow at 3pm")
        val approvedReq = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        val p = c.state.value.pending as PendingAction.Permission
        assertEquals(approvedReq.id, p.request!!.id)
        val done = c.allowPermission()
        assertEquals(listOf(CompanionPermission.CALENDAR), req.asked)
        assertEquals(2, cal.calls.size)
        assertTrue(done, ActionClaims.claimsDone(done))
        assertNull(c.state.value.pending)
        // Single use: the request can't be approved again after the retry.
        assertNull(reg.approve(approvedReq.id))
    }

    @Test fun permissionGrantAfterTheApprovalWindowReAsksInsteadOfRunning() = runTest {
        val cal = FakeTool(
            ToolNames.ADD_CALENDAR_EVENT,
            requiresConfirmation = true,
            results = ArrayDeque(listOf(ToolResult.permissionRequired("android.permission.WRITE_CALENDAR", "cal"), ToolResult.success("added"))),
        )
        val c = ChatController(
            tools = ToolRegistry(listOf(cal), clock = { now }),
            backend = backend,
            systemPrompt = "t",
            reactionMs = 0,
            clock = { now },
            permissionRequester = FakeRequester(PermissionStatus.GRANTED),
        )
        c.send("add dentist to my calendar tomorrow at 3pm")
        c.respondToConfirmation(true)
        now += 5 * 60_000 // user spent 5 minutes in system settings
        val r = c.allowPermission()
        assertEquals(1, cal.calls.size)
        assertTrue(r, r.contains("didn't hear back"))
        assertFalse(r, ActionClaims.claimsDone(r))
    }

    // ---- approval reuse after a permission grant (Lead decision on #27's registry) ----------------------------

    private fun gatedReminder(vararg results: ToolResult) =
        FakeTool(ToolNames.SET_REMINDER, requiresConfirmation = true, results = ArrayDeque(results.toList()))

    @Test fun notificationSettingsCardsGoThroughTheRequesterAsNotifications() = runTest {
        // Both "open notification settings" values map to NOTIFICATIONS, so allowPermission() asks the requester for it
        // (it opens the app's or the Reminders channel's settings page) and re-dispatches once when it's back on.
        assertEquals(CompanionPermission.NOTIFICATIONS, CompanionPermission.fromAndroidName(CompanionPermission.NOTIFICATION_SETTINGS))
        assertEquals(
            CompanionPermission.NOTIFICATIONS,
            CompanionPermission.fromAndroidName(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS),
        )
        for ((settings, prompt) in listOf(
            CompanionPermission.NOTIFICATION_SETTINGS to PersonaLines.NOTIFICATIONS_OFF_PROMPT,
            CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS to PersonaLines.REMINDERS_CHANNEL_OFF,
        )) {
            val rem = gatedReminder(ToolResult.permissionRequired(settings, "off"), ToolResult.success("Reminder set"))
            val req = FakeRequester(PermissionStatus.GRANTED)
            val c = ChatController(
                tools = ToolRegistry(listOf(rem), clock = { now }),
                backend = backend,
                systemPrompt = "t",
                reactionMs = 0,
                clock = { now },
                permissionRequester = req,
            )
            c.send("remind me to call mom in 10 minutes")
            c.respondToConfirmation(true)
            val p = c.state.value.pending as PendingAction.Permission
            assertEquals(settings, p.permission)
            assertEquals(prompt, p.prompt)
            val done = c.allowPermission()
            assertEquals(settings, listOf(CompanionPermission.NOTIFICATIONS), req.asked)
            assertEquals(2, rem.calls.size)
            assertTrue(done, ActionClaims.claimsDone(done))
            assertNull(c.state.value.pending)
        }
    }

    @Test fun notificationSettingsStillOffAfterTheRequesterSavesNothing() = runTest {
        for (settings in listOf(CompanionPermission.NOTIFICATION_SETTINGS, CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS)) {
            // The tool re-checks on the one half-fixed re-dispatch (app page only) and is still blocked.
            val rem = gatedReminder(
                ToolResult.permissionRequired(settings, "off"),
                ToolResult.permissionRequired(settings, "still off"),
                ToolResult.success("Reminder set"),
            )
            val req = FakeRequester(PermissionStatus.DENIED)
            val c = ChatController(
                tools = ToolRegistry(listOf(rem), clock = { now }),
                backend = backend,
                systemPrompt = "t",
                reactionMs = 0,
                clock = { now },
                permissionRequester = req,
            )
            c.send("remind me to call mom in 10 minutes")
            c.respondToConfirmation(true)
            val r = c.allowPermission()
            assertEquals(settings, listOf(CompanionPermission.NOTIFICATIONS), req.asked)
            val expectedCalls = if (settings == CompanionPermission.NOTIFICATION_SETTINGS) 2 else 1
            assertEquals(settings, expectedCalls, rem.calls.size)
            assertFalse(r, ActionClaims.claimsDone(r))
            assertNull(c.state.value.pending)
        }
    }

    // ---- settings_unavailable and the half-fixed re-dispatch (QA review of #164) ---------------------------------

    private fun requesterChat(rem: FakeTool, req: FakeRequester, reg: ToolRegistry = ToolRegistry(listOf(rem), clock = { now })) =
        ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now }, permissionRequester = req)

    @Test fun noSettingsScreenOpensSaysSoAndStartsNoRetry() = runTest {
        for (settings in listOf(CompanionPermission.NOTIFICATION_SETTINGS, CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS)) {
            val rem = gatedReminder(ToolResult.permissionRequired(settings, "off"), ToolResult.success("Reminder set"))
            val reg = ToolRegistry(listOf(rem), clock = { now })
            val c = requesterChat(rem, FakeRequester(PermissionStatus.SETTINGS_UNAVAILABLE), reg)
            c.send("remind me to call mom in 10 minutes")
            val card = (c.state.value.pending as PendingAction.Confirm).request!!
            c.respondToConfirmation(true)
            val r = c.allowPermission()
            // The line follows the route that was asked: the app's notification settings or the Reminders channel.
            val expected =
                if (settings == CompanionPermission.NOTIFICATION_SETTINGS) {
                    PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS
                } else {
                    PersonaLines.SETTINGS_COULDNT_OPEN
                }
            assertEquals(settings, expected, r)
            assertNotEquals(settings, PersonaLines().permissionDenied(), r)
            assertNull(settings, c.state.value.pending)
            assertEquals(settings, 1, rem.calls.size) // no re-dispatch
            assertNull(settings, reg.approve(card.id)) // nothing re-armed: no 2-minute retry is waiting
            now += 60_000
            assertEquals(settings, "", c.onPermissionResult(granted = true)) // a late "back from settings" does nothing
            assertEquals(settings, 1, rem.calls.size)
        }
    }

    /**
     * Pin: every card value that can reach settings_unavailable, and the line it gets. On the requester path that's any
     * value [CompanionPermission.fromAndroidName] maps (the requester interface may return SETTINGS_UNAVAILABLE for any
     * group). On the card-only path it's the notification Settings routes, and the mapping is the same for any value.
     * Each of them must be listed in a [SettingsRoute] with a pinned line. Only the Reminders channel says Reminders;
     * exact alarms, calendar and any unlisted value get [PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC].
     */
    @Test fun everySettingsUnavailableRouteIsExplicitlyMapped() = runTest {
        val explicit =
            mapOf(
                SettingsRoute.APP_NOTIFICATION_SETTINGS to PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS,
                SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS to PersonaLines.SETTINGS_COULDNT_OPEN,
                SettingsRoute.POST_NOTIFICATIONS_DENIED to PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS,
                SettingsRoute.EXACT_ALARMS to PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC,
                SettingsRoute.CALENDAR to PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC,
            )
        // A new SettingsRoute fails here until its line is pinned above (production's `when` won't compile either).
        assertEquals(SettingsRoute.entries.toSet(), explicit.keys)
        val generic = PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC
        assertFalse(generic, generic.contains("Reminders", ignoreCase = true))
        val routes =
            (CompanionPermission.entries.flatMap { it.androidNames } + SettingsRoute.entries.flatMap { it.cardValues })
                .distinct()
        assertTrue(routes.containsAll(listOf("android.permission.SCHEDULE_EXACT_ALARM", "android.permission.POST_NOTIFICATIONS")))
        // A new permission (or card value) fails here until a SettingsRoute lists it.
        for (route in routes) assertNotNull(route, SettingsRoute.of(route))
        // An unlisted value still gets the generic line (guarded default), never the Reminders one.
        assertEquals(generic, ChatController(tools = ToolRegistry(emptyList()), backend = backend, systemPrompt = "t").settingsUnavailableLine("x.UNKNOWN"))
        // Requester path for every value it can ask about (fromAndroidName maps it); the card-only path for every value.
        for (route in routes) for (requester in listOf(true, false)) {
            if (requester && CompanionPermission.fromAndroidName(route) == null) continue // e.g. USE_EXACT_ALARM: no group to ask
            val rem = gatedReminder(ToolResult.permissionRequired(route, "off"), ToolResult.success("Reminder set"))
            val reg = ToolRegistry(listOf(rem), clock = { now })
            val c =
                if (requester) {
                    requesterChat(rem, FakeRequester(PermissionStatus.SETTINGS_UNAVAILABLE), reg)
                } else {
                    ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
                }
            c.send("remind me to call mom in 10 minutes")
            val card = (c.state.value.pending as PendingAction.Confirm).request!!
            c.respondToConfirmation(true)
            val r = if (requester) c.allowPermission() else c.onSettingsUnavailable()
            assertEquals(route, explicit.getValue(SettingsRoute.of(route)!!), r)
            if (SettingsRoute.of(route) != SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS) {
                assertNotEquals(route, PersonaLines.SETTINGS_COULDNT_OPEN, r)
                assertFalse(route, r.contains("Reminders", ignoreCase = true))
            }
            assertTrue(
                route,
                c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains(CompanionPermission.SETTINGS_UNAVAILABLE_ERROR) },
            )
            // No 2-minute retry for any route.
            assertNull(route, c.state.value.pending)
            assertEquals(route, 1, rem.calls.size)
            assertNull(route, reg.approve(card.id))
            now += 60_000
            assertEquals(route, "", c.onPermissionResult(granted = true))
            assertEquals(route, 1, rem.calls.size)
        }
    }

    @Test fun permanentlyDeniedPostNotificationsWithNoSettingsScreenSaysTurnOnNotifications() = runTest {
        val post = "android.permission.POST_NOTIFICATIONS"
        assertEquals(SettingsRoute.POST_NOTIFICATIONS_DENIED, SettingsRoute.of(post))
        // Requester path: permanently denied, so ActivityPermissionRequester opens the app's notification settings, and none opens.
        // Card-only path: the same card answered with onSettingsUnavailable() gets the same line.
        for (requester in listOf(true, false)) {
            val rem = gatedReminder(ToolResult.permissionRequired(post, "off"), ToolResult.success("Reminder set"))
            val reg = ToolRegistry(listOf(rem), clock = { now })
            val c =
                if (requester) {
                    requesterChat(rem, FakeRequester(PermissionStatus.SETTINGS_UNAVAILABLE), reg)
                } else {
                    ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
                }
            c.send("remind me to call mom in 10 minutes")
            val card = (c.state.value.pending as PendingAction.Confirm).request!!
            c.respondToConfirmation(true)
            val r = if (requester) c.allowPermission() else c.onSettingsUnavailable()
            assertEquals("requester=$requester", PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS, r)
            assertFalse(r, r.contains("Reminders"))
            assertNull(c.state.value.pending)
            assertNull(reg.approve(card.id))
            now += 60_000
            assertEquals("", c.onPermissionResult(granted = true))
            assertEquals(1, rem.calls.size)
        }
    }

    @Test fun exactAlarmsSettingsUnavailableNeverGetsTheRemindersLine() = runTest {
        val alarm = FakeTool(
            ToolNames.SET_REMINDER,
            requiresConfirmation = true,
            results = ArrayDeque(listOf(ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "exact"), ToolResult.success("set"))),
        )
        val reg = ToolRegistry(listOf(alarm), clock = { now })
        val c = requesterChat(alarm, FakeRequester(PermissionStatus.SETTINGS_UNAVAILABLE), reg)
        c.send("remind me to call mom in 10 minutes")
        val card = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        val r = c.allowPermission()
        assertEquals(PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC, r)
        assertNotEquals(PersonaLines.SETTINGS_COULDNT_OPEN, r)
        assertFalse(r, r.contains("Reminders", ignoreCase = true))
        assertNull(c.state.value.pending)
        assertNull(reg.approve(card.id))
        now += 120_000
        assertEquals("", c.onPermissionResult(granted = true))
        assertEquals(1, alarm.calls.size)
    }

    @Test fun uiPathNoSettingsScreenIsTheSameDistinctOutcome() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, "off"),
            ToolResult.success("Reminder set"),
        )
        val reg = ToolRegistry(listOf(rem), clock = { now })
        val c = ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        val card = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        assertEquals(PersonaLines.SETTINGS_COULDNT_OPEN, c.onSettingsUnavailable())
        assertNull(c.state.value.pending)
        assertEquals(1, rem.calls.size)
        assertNull(reg.approve(card.id))
        assertTrue(
            c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains(CompanionPermission.SETTINGS_UNAVAILABLE_ERROR) },
        )
    }

    @Test fun uiPathNoAppNotificationSettingsScreenSaysTurnOnNotifications() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired(CompanionPermission.NOTIFICATION_SETTINGS, "off"),
            ToolResult.success("Reminder set"),
        )
        val reg = ToolRegistry(listOf(rem), clock = { now })
        val c = ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        val card = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        assertEquals(PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS, c.onSettingsUnavailable())
        assertNull(c.state.value.pending)
        assertEquals(1, rem.calls.size)
        assertNull(reg.approve(card.id)) // no 2-minute retry is waiting
        now += 60_000
        assertEquals("", c.onPermissionResult(granted = true, backFromSettings = true))
        assertEquals(1, rem.calls.size)
    }

    @Test fun channelOnlyBackFromSettingsGrantedDispatchesExactlyOnce() = runTest {
        // Only the Reminders channel was off (the app's notifications were on): the card opens the channel page, and
        // coming back with it on re-dispatches the approved call exactly once, with no second card and no repeat.
        val rem = gatedReminder(
            ToolResult.permissionRequired(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, "channel off"),
            ToolResult.success("Reminder set"),
            ToolResult.success("Reminder set"),
        )
        val reg = ToolRegistry(listOf(rem), clock = { now })
        val c = ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        val card = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        val p = c.state.value.pending as PendingAction.Permission
        assertEquals(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, p.permission)
        assertEquals(PersonaLines.REMINDERS_CHANNEL_OFF, p.prompt)
        assertEquals(1, rem.calls.size)
        val done = c.onPermissionResult(granted = true, backFromSettings = true)
        assertTrue(done, ActionClaims.claimsDone(done))
        assertEquals("exactly one re-dispatch", 2, rem.calls.size)
        assertEquals(rem.calls[0], rem.calls[1]) // the same approved call, identical args
        assertNull(c.state.value.pending)
        assertNull(reg.approve(card.id)) // the one re-dispatch is spent
        // A second "back from settings" (e.g. onResume firing twice) runs nothing more.
        assertEquals("", c.onPermissionResult(granted = true, backFromSettings = true))
        assertEquals(2, rem.calls.size)
    }

    @Test fun halfFixedAppOnChannelStillOffReDispatchesOnceToTheChannelCardThenStops() = runTest {
        val channelOff = ToolResult(
            false,
            PersonaLines.REMINDERS_CHANNEL_OFF,
            data = """{"error":"reminders_channel_disabled"}""",
            needsPermission = CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS,
        )
        val rem = gatedReminder(
            ToolResult.permissionRequired(CompanionPermission.NOTIFICATION_SETTINGS, "off"),
            channelOff,
            channelOff,
        )
        val req = FakeRequester(PermissionStatus.DENIED) // the channel still reads as "notifications off"
        val c = requesterChat(rem, req)
        c.send("remind me to call mom in 10 minutes")
        c.respondToConfirmation(true)
        c.allowPermission()
        assertEquals(2, rem.calls.size) // exactly one re-dispatch
        val p = c.state.value.pending as PendingAction.Permission
        assertEquals(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, p.permission)
        assertEquals(PersonaLines.REMINDERS_CHANNEL_STILL_OFF, p.prompt)
        // Still off after the channel page: the plain denial, no third dispatch, no loop.
        val r = c.allowPermission()
        assertEquals(PersonaLines().permissionDenied(), r)
        assertEquals(2, rem.calls.size)
        assertNull(c.state.value.pending)
    }

    @Test fun halfFixedViaTheUiPathAlsoReachesTheChannelCardButNotNowDoesNot() = runTest {
        val channelOff = ToolResult.permissionRequired(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, "channel off")
        for (back in listOf(true, false)) {
            val rem = gatedReminder(ToolResult.permissionRequired(CompanionPermission.NOTIFICATION_SETTINGS, "off"), channelOff)
            val c = ChatController(
                tools = ToolRegistry(listOf(rem), clock = { now }),
                backend = backend,
                systemPrompt = "t",
                reactionMs = 0,
                clock = { now },
            )
            c.send("remind me to call mom in 10 minutes")
            c.respondToConfirmation(true)
            c.onPermissionResult(granted = false, backFromSettings = back)
            if (back) {
                assertEquals(2, rem.calls.size)
                assertEquals(PersonaLines.REMINDERS_CHANNEL_STILL_OFF, (c.state.value.pending as PendingAction.Permission).prompt)
            } else {
                assertEquals("Not now never re-dispatches", 1, rem.calls.size)
                assertNull(c.state.value.pending)
            }
        }
    }

    @Test fun halfFixedThenChannelFixedSetsTheReminderExactlyOnce() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired(CompanionPermission.NOTIFICATION_SETTINGS, "off"),
            ToolResult.permissionRequired(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS, "channel off"),
            ToolResult.success("Reminder set"),
        )
        val reg = ToolRegistry(listOf(rem), clock = { now })
        val req = FakeRequester(PermissionStatus.DENIED)
        val c = requesterChat(rem, req, reg)
        c.send("remind me to call mom in 10 minutes")
        val card = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        c.allowPermission() // half fixed -> channel card
        assertEquals(2, rem.calls.size)
        req.answer = PermissionStatus.GRANTED
        c.allowPermission() // the re-armed approval was spent on the re-dispatch: a fresh Allow card, nothing ran yet
        assertEquals(2, rem.calls.size)
        assertTrue(c.state.value.pending is PendingAction.Confirm)
        val done = c.respondToConfirmation(true)
        assertTrue(done, ActionClaims.claimsDone(done))
        assertEquals(3, rem.calls.size) // first try, half-fixed re-dispatch, the one that set it: set once, never twice
        assertNull(c.state.value.pending)
        assertNull(reg.approve(card.id)) // nothing left that could set it again
        assertEquals("", c.allowPermission())
        assertEquals("", c.onPermissionResult(granted = true, backFromSettings = true))
        assertEquals(3, rem.calls.size)
    }

    @Test fun halfFixedAfterTheWindowExpiredIsTheDenialNotANewCard() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired(CompanionPermission.NOTIFICATION_SETTINGS, "off"),
            ToolResult.success("Reminder set"),
        )
        val c = requesterChat(rem, FakeRequester(PermissionStatus.DENIED))
        c.send("remind me to call mom in 10 minutes")
        c.respondToConfirmation(true)
        now += 10 * 60_000 // well past the approval window
        val r = c.allowPermission()
        assertEquals(PersonaLines().permissionDenied(), r)
        assertEquals(1, rem.calls.size)
        assertNull(c.state.value.pending)
    }

    @Test fun grantWithinTheWindowReDispatchesOnceWithNoSecondCard() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "notifs"),
            ToolResult.success("Reminder set"),
        )
        val reg = ToolRegistry(listOf(rem), clock = { now })
        val c = ChatController(tools = reg, backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        val card = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        assertTrue(c.state.value.pending is PendingAction.Permission)
        now += 60_000 // a minute in the system dialog: still inside the 2-minute window
        val done = c.onPermissionResult(granted = true)
        assertNull(c.state.value.pending) // no second Allow card
        assertEquals(2, rem.calls.size)
        assertEquals(rem.calls[0], rem.calls[1]) // identical args
        assertTrue(done, ActionClaims.claimsDone(done))
        assertNull(reg.approve(card.id)) // the one re-dispatch is spent
    }

    @Test fun grantAfterTheWindowReAsksAndYesGetsAFreshCard() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "notifs"),
            ToolResult.success("Reminder set"),
        )
        val c = ChatController(tools = ToolRegistry(listOf(rem), clock = { now }), backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        val first = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        now += 3 * 60_000 // window over
        val r = c.onPermissionResult(granted = true)
        assertEquals(1, rem.calls.size) // nothing re-ran
        assertTrue(r, r.contains("didn't hear back"))
        assertFalse(r, ActionClaims.claimsDone(r))
        assertNull(c.state.value.pending)
        c.send("yes")
        val fresh = (c.state.value.pending as PendingAction.Confirm).request!!
        assertNotEquals(first.id, fresh.id)
        assertEquals(1, rem.calls.size)
        c.respondToConfirmation(true)
        assertEquals(2, rem.calls.size)
    }

    @Test fun secondRetryNeedsAFreshCard() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "notifs"),
            ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "exact"),
            ToolResult.success("Reminder set"),
        )
        val c = ChatController(tools = ToolRegistry(listOf(rem), clock = { now }), backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        val first = (c.state.value.pending as PendingAction.Confirm).request!!
        c.respondToConfirmation(true)
        c.onPermissionResult(granted = true) // retry #1: reuses the approval
        val p2 = c.state.value.pending as PendingAction.Permission
        assertEquals("android.permission.SCHEDULE_EXACT_ALARM", p2.permission)
        assertEquals(2, rem.calls.size)
        val ask = c.onPermissionResult(granted = true) // retry #2: needs a new Allow
        val card = (c.state.value.pending as PendingAction.Confirm).request!!
        assertNotEquals(first.id, card.id)
        assertEquals(2, rem.calls.size)
        assertFalse(ask, ActionClaims.claimsDone(ask))
        val done = c.respondToConfirmation(true)
        assertEquals(3, rem.calls.size)
        assertTrue(done, ActionClaims.claimsDone(done))
    }

    // ---- exact alarms are optional for set_reminder (Android 14+ denies SCHEDULE_EXACT_ALARM by default) ----

    private val lateNote = "Reminder set. Without the Alarms & reminders permission it may be up to about an hour late, or later while the phone is asleep."

    @Test fun exactAlarmDenialReDispatchesAndReturnsOkWithTheLateNote() = runTest {
        val rem = gatedReminder(ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "exact"), ToolResult.success(lateNote))
        val c = ChatController(tools = ToolRegistry(listOf(rem), clock = { now }), backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        c.respondToConfirmation(true)
        assertEquals("android.permission.SCHEDULE_EXACT_ALARM", (c.state.value.pending as PendingAction.Permission).permission)
        val r = c.onPermissionResult(granted = false)
        assertEquals("re-dispatched once, with the same approval (no second card)", 2, rem.calls.size)
        assertNull(c.state.value.pending)
        assertTrue(r, ActionClaims.claimsDone(r))
        assertTrue("the shown line keeps the tool's caveat: $r", r.contains("may be up to about an hour late, or later while the phone is asleep"))
        // QA #262: set_reminder is not in RESULT_TEXT_TOOLS, so the persona caveat must carry the Settings how-to.
        assertTrue("visible chat also says how to turn Alarms & reminders on: $r", r.contains("You can turn it on for Companion in your phone's Settings anytime."))
        assertTrue(r, r.contains(PersonaLines.INEXACT_REMINDER_CAVEAT))
        assertFalse("no on-time promise after they flip it: $r", r.contains("on time"))
        assertFalse("no automatic retry promise: $r", Regex("""(?i)\bI(?:'ll| will)\b""").containsMatchIn(r.substringAfter("Heads up:")))
        val tool = c.history.last { it.role == ChatMessage.Role.TOOL }
        assertFalse(tool.content, tool.content.contains("Permission denied"))
        assertTrue(tool.content, tool.content.contains("may be up to about an hour late, or later while the phone is asleep"))
    }

    @Test fun exactAlarmSettingsLeftOffViaAllowAlsoSetsTheReminder() = runTest {
        val rem = gatedReminder(ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "exact"), ToolResult.success(lateNote))
        val req = FakeRequester(PermissionStatus.DENIED)
        val c = ChatController(
            tools = ToolRegistry(listOf(rem), clock = { now }),
            backend = backend,
            systemPrompt = "t",
            reactionMs = 0,
            clock = { now },
            permissionRequester = req,
        )
        c.send("remind me to call mom in 10 minutes")
        c.respondToConfirmation(true)
        val r = c.allowPermission() // the user came back from Alarms & reminders with it still off
        assertEquals(listOf(CompanionPermission.EXACT_ALARMS), req.asked)
        assertEquals(2, rem.calls.size)
        assertNull(c.state.value.pending)
        assertTrue(r, ActionClaims.claimsDone(r))
        assertTrue("Settings how-to survives the Allow-then-still-off path: $r", r.contains(PersonaLines.INEXACT_REMINDER_CAVEAT))
    }

    @Test fun notificationDenialForAReminderIsStillDenied() = runTest {
        val rem = gatedReminder(ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "notifs"), ToolResult.success("Reminder set"))
        val c = ChatController(tools = ToolRegistry(listOf(rem), clock = { now }), backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        c.respondToConfirmation(true)
        val r = c.onPermissionResult(granted = false)
        assertEquals(1, rem.calls.size)
        assertFalse(r, ActionClaims.claimsDone(r))
        assertTrue(c.history.last { it.role == ChatMessage.Role.TOOL }.content.contains("Permission denied"))
    }

    @Test fun exactAlarmDenialAfterANotificationGrantNeedsTheUsualFreshCardNotADenial() = runTest {
        val rem = gatedReminder(
            ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "notifs"),
            ToolResult.permissionRequired("android.permission.SCHEDULE_EXACT_ALARM", "exact"),
            ToolResult.success(lateNote),
        )
        val c = ChatController(tools = ToolRegistry(listOf(rem), clock = { now }), backend = backend, systemPrompt = "t", reactionMs = 0, clock = { now })
        c.send("remind me to call mom in 10 minutes")
        c.respondToConfirmation(true)
        c.onPermissionResult(granted = true)
        val ask = c.onPermissionResult(granted = false) // exact alarms: no
        assertTrue("one approval-free retry was spent: a fresh Allow card", c.state.value.pending is PendingAction.Confirm)
        assertFalse(ask, ActionClaims.claimsDone(ask))
        assertFalse(c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains("Permission denied") })
        val done = c.respondToConfirmation(true)
        assertEquals(3, rem.calls.size)
        assertTrue(done, ActionClaims.claimsDone(done))
    }

    @Test fun exactAlarmsAreOptionalOnlyForSetReminder() {
        assertTrue(ChatController.optionalPermission(ToolNames.SET_REMINDER, "android.permission.SCHEDULE_EXACT_ALARM"))
        assertFalse(ChatController.optionalPermission(ToolNames.SET_REMINDER, "android.permission.POST_NOTIFICATIONS"))
        assertFalse(ChatController.optionalPermission(ToolNames.SET_ALARM, "android.permission.SCHEDULE_EXACT_ALARM"))
    }

    @Test fun stubRequesterUnknownCountsAsNotGranted() = runTest {
        val c = ChatController(
            tools = ToolRegistry(listOf(alarm)),
            backend = backend,
            systemPrompt = "t",
            reactionMs = 0,
            permissionRequester = FakeRequester(PermissionStatus.UNKNOWN),
        )
        c.send("set an alarm for 7am")
        if (c.state.value.pending is PendingAction.Confirm) c.respondToConfirmation(true)
        assertTrue(c.state.value.pending is PendingAction.Permission)
        val r = c.allowPermission()
        assertNull(c.state.value.pending)
        assertFalse(r, ActionClaims.claimsDone(r))
    }

    @Test fun permissionDeniedDoesNotRetry() = runTest {
        val c = controller()
        c.send("set an alarm for 7am")
        avatar.clear()
        c.onPermissionResult(granted = false)
        assertEquals(1, alarm.calls.size)
        assertNull(c.state.value.pending)
        assertEquals(listOf(THINKING, TALKING, CONCERNED, IDLE), avatar)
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
        // STORE.md §6.3 R10: the fixed step-out line plus the crisis card (the card lists 988 etc., see CrisisResources).
        assertEquals(com.kokannadian.companion.chat.compliance.ComplianceCopy.CRISIS_LINE, r)
        assertEquals(SystemCard.CRISIS, c.state.value.messages.last().system)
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
