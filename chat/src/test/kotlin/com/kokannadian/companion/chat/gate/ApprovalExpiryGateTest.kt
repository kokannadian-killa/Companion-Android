package com.kokannadian.companion.chat.gate

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * QA: approval-card expiry and "don't ask again" exclusions end to end through [ChatController] (fake tools, fake
 * clock, JVM only). Registry-level boundaries live in :core ApprovalExpiryAndAutoApproveTest.
 *
 * Rule (Lead decision 3): an unanswered card expires after 2 minutes and counts as denied: 0 invocations, nothing
 * pending, Maya says so, and asking again shows a new card.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ApprovalExpiryGateTest {
    private inner class FakeTool(
        override val name: String,
        override val allowsAutoApprove: Boolean = name != ToolNames.ADD_CALENDAR_EVENT,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val invocations = mutableListOf<String>()

        override fun approvalSummary(argsJson: String) = "do $name"

        override suspend fun invoke(argsJson: String): ToolResult {
            invocations += argsJson
            return ToolResult.success("ok")
        }
    }

    private object QuietBackend : LlmBackend {
        override val id = "quiet"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ) = LlmReply("Hey you!")
    }

    private val calendar = FakeTool(ToolNames.ADD_CALENDAR_EVENT)
    private val reminder = FakeTool(ToolNames.SET_REMINDER)
    private val alarm = FakeTool(ToolNames.SET_ALARM)
    private val timer = FakeTool(ToolNames.START_TIMER)
    private val note = FakeTool(ToolNames.CREATE_NOTE)
    private val stateChanging = listOf(calendar, reminder, alarm, timer, note)

    /** Requests the deterministic IntentParser routes to each tool. */
    private val requestFor =
        mapOf(
            ToolNames.ADD_CALENDAR_EVENT to "add dentist to my calendar tomorrow at 3pm",
            ToolNames.SET_REMINDER to "remind me to call mom at 6 pm",
            ToolNames.SET_ALARM to "set an alarm for 7am",
            ToolNames.START_TIMER to "set a timer for 10 minutes",
            ToolNames.CREATE_NOTE to "take a note: buy oat milk",
        )

    private val ttl = ApprovalRequest.TTL_MILLIS
    private var now = 1_000_000L
    private val autoApprove = InMemoryAutoApproveStore()
    private lateinit var registry: ToolRegistry

    private fun controller(clock: () -> Long = { now }): ChatController {
        registry = ToolRegistry(stateChanging, clock = clock, autoApprove = autoApprove)
        return ChatController(
            tools = registry,
            backend = QuietBackend,
            safety = KeywordReplySafety(),
            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
            systemPrompt = "test persona",
            streamChunkDelayMs = 0,
            reactionMs = 0,
            clock = clock,
        )
    }

    private fun total() = stateChanging.sumOf { it.invocations.size }

    private fun card(c: ChatController): ApprovalRequest {
        val p = c.state.value.pending
        assertTrue("expected an approval card, got $p", p is PendingAction.Confirm && p.request != null)
        return (p as PendingAction.Confirm).request!!
    }

    // ---- (1) expiry ----------------------------------------------------------------------------

    @Test fun allowAt1m59RunsTheToolOnce() =
        runTest {
            for (tool in stateChanging) {
                for (answer in listOf("tap", "yes")) {
                    val before = tool.invocations.size
                    val c = controller()
                    c.send(requestFor.getValue(tool.name))
                    card(c)
                    now += 119_000
                    if (answer == "tap") c.respondToConfirmation(accept = true) else c.send("yes")
                    assertEquals("${tool.name} $answer at 1:59", before + 1, tool.invocations.size)
                    assertNull(c.state.value.pending)
                }
            }
            assertEquals(10, total())
        }

    @Test fun allowAt2m00OrLaterIsDeniedAndReAskingPromptsAgain() =
        runTest {
            for (offset in listOf(ttl, ttl + 1, 10 * 60_000L)) {
                for (tool in stateChanging) {
                    for (answer in listOf("tap", "yes")) {
                        val c = controller()
                        c.send(requestFor.getValue(tool.name))
                        val first = card(c)
                        now += offset
                        val reply = if (answer == "tap") c.respondToConfirmation(accept = true) else c.send("yes")
                        val why = "${tool.name} $answer at +${offset}ms"
                        assertEquals("$why: invocations", 0, total())
                        assertNull("$why: still pending", c.state.value.pending)
                        assertTrue("$why: Maya should say it expired: \"$reply\"", reply.contains("didn't hear back"))
                        assertNull("$why: expired request still approvable", registry.approve(first.id))
                        // A second late answer has nothing to approve.
                        assertEquals("", c.respondToConfirmation(accept = true))
                        assertEquals(0, total())
                        // Asking again shows a new card with a fresh 2-minute window.
                        c.send(requestFor.getValue(tool.name))
                        val second = card(c)
                        assertNotEquals(first.id, second.id)
                        assertEquals(now + ttl, second.expiresAtMillis)
                        c.respondToConfirmation(accept = false)
                        assertEquals(0, total())
                    }
                }
            }
        }

    @Test fun expiryIsPerCard() =
        runTest {
            val c = controller()
            val t0 = now
            c.send(requestFor.getValue(ToolNames.SET_REMINDER))
            val first = card(c)
            now = t0 + 90_000
            c.send(requestFor.getValue(ToolNames.SET_ALARM)) // replaces (dismisses) the reminder card
            val second = card(c)
            assertEquals(ToolNames.SET_ALARM, second.tool)
            assertEquals(t0 + 90_000 + ttl, second.expiresAtMillis)
            now = t0 + ttl + 30_000 // the first card would be expired; the second is 60 s old
            c.respondToConfirmation(accept = true)
            assertEquals(1, alarm.invocations.size)
            assertEquals(0, reminder.invocations.size)
            assertNull(registry.approve(first.id))
        }

    /**
     * The timer that #24 added in :app (`ChatScreen.kt`, `LaunchedEffect(card.request.id)`): wait until
     * `expiresAtMillis`, then call `expirePendingIfStale()`. The same steps run here against the real controller, with
     * the clock tied to virtual time, and no user input at all. (:app has no Compose/Robolectric test setup and there's
     * no emulator, so the composable itself is covered by TEST_APK §9.4 on a device.)
     */
    @Test fun unansweredCardExpiresWhenTheUiTimerFires() =
        runTest {
            val base = now
            val c = controller(clock = { base + testScheduler.currentTime })
            c.send(requestFor.getValue(ToolNames.SET_REMINDER))
            val req = card(c)
            launch {
                // ChatScreen.kt: delay((req.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0)); vm.expireStaleApproval()
                delay((req.expiresAtMillis - (base + testScheduler.currentTime)).coerceAtLeast(0))
                c.expirePendingIfStale()
            }
            advanceTimeBy(ttl - 1_000)
            runCurrent()
            assertEquals("still pending at 1:59", req.id, card(c).id)
            advanceTimeBy(1_001)
            runCurrent()
            assertNull("card should have expired by itself", c.state.value.pending)
            assertTrue(
                c.state.value.messages
                    .any { !it.fromUser && it.text.contains("didn't hear back") },
            )
            assertNull(registry.approve(req.id))
            assertEquals("", c.respondToConfirmation(accept = true))
            assertEquals(0, total())
        }

    /**
     * TODO(Persona & Chat; Actions for the clock): #27 review SHOULD 1, partly fixed by #24. On main the only timer is
     * the one in `ChatScreen` (above). [ChatController] itself never expires a card, so any surface that doesn't run that
     * LaunchedEffect (the planned overlay, a notification action, a future surface) keeps showing a live-looking Allow
     * button after 2 minutes. A late tap is still denied (tests above), so this is not a bypass. Fix if wanted: give
     * ChatController a CoroutineScope and start the expiry job when it sets a Confirm card, then remove @Ignore.
     * Un-ignored on 2026-10-29 at main 63a0020: fails, because the card is still pending after 2:01.
     */
    @Ignore("TODO(Persona & Chat): ChatController has no expiry timer of its own; only ChatScreen's LaunchedEffect expires cards")
    @Test
    fun unansweredCardExpiresByItselfWithoutAUiTimer() =
        runTest {
            val base = now
            val c = controller(clock = { base + testScheduler.currentTime })
            c.send(requestFor.getValue(ToolNames.SET_REMINDER))
            card(c)
            advanceTimeBy(ttl + 1_000)
            runCurrent()
            assertNull("card should have expired by itself", c.state.value.pending)
            assertTrue(
                "Maya should say it expired",
                c.state.value.messages
                    .any { !it.fromUser && it.text.contains("didn't hear back") },
            )
            assertEquals(0, total())
        }

    // ---- (2) "don't ask again" exclusions through chat ------------------------------------------

    @Test fun calendarAlwaysShowsACardEvenAfterAskingToSkipIt() =
        runTest {
            val c = controller()
            assertFalse("setAutoApprove must reject add_calendar_event", registry.setAutoApprove(ToolNames.ADD_CALENDAR_EVENT, true))
            autoApprove.set(ToolNames.ADD_CALENDAR_EVENT, true) // tampered store
            c.send(requestFor.getValue(ToolNames.ADD_CALENDAR_EVENT))
            card(c)
            assertEquals(0, calendar.invocations.size)
            c.respondToConfirmation(accept = false)
            assertEquals(0, calendar.invocations.size)
            c.send(requestFor.getValue(ToolNames.ADD_CALENDAR_EVENT))
            c.respondToConfirmation(accept = true)
            assertEquals("runs only with Allow", 1, calendar.invocations.size)
        }

    @Test fun skippingOneToolKeepsTheCardForEveryOtherTool() =
        runTest {
            val c = controller()
            assertTrue(registry.setAutoApprove(ToolNames.SET_REMINDER, true))
            c.send(requestFor.getValue(ToolNames.SET_REMINDER))
            assertNull("skipped tool runs without a card", c.state.value.pending)
            assertEquals(1, reminder.invocations.size)
            for (tool in stateChanging - reminder) {
                c.send(requestFor.getValue(tool.name))
                assertEquals(tool.name, card(c).tool)
                assertEquals("${tool.name} ran without Allow", 0, tool.invocations.size)
                c.respondToConfirmation(accept = false)
            }
        }
}
