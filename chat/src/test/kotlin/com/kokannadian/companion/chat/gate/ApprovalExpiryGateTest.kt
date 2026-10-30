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
import kotlinx.coroutines.CoroutineScope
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

    private fun controller(
        clock: () -> Long = { now },
        scope: CoroutineScope? = null,
    ): ChatController {
        registry = ToolRegistry(stateChanging, clock = clock, autoApprove = autoApprove, expiryScope = scope)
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
            expiryScope = scope,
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
     * Manual fallback for a host without an expiry scope: wait until `expiresAtMillis`, then call
     * `expirePendingIfStale()`. (#24's ChatScreen timer that did this was removed in reminder-hardening: the registry
     * owns expiry now, see [unansweredCardExpiresByItselfWithoutAUiTimer].)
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
     * #27 review SHOULD 1, fixed in reminder-hardening: the ToolRegistry owns a timer per card (in the session scope)
     * and publishes the expiry; ChatController observes it. No UI timer exists any more, and the card still expires.
     */
    @Test
    fun unansweredCardExpiresByItselfWithoutAUiTimer() =
        runTest {
            val base = now
            val c = controller(clock = { base + testScheduler.currentTime }, scope = backgroundScope)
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
