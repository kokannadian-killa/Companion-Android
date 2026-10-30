package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Approval expiry owned by the ToolRegistry (lead decision, QA review of #27): with `expiryScope`, the registry's
 * timer expires an unanswered card at 2 minutes and the controller, observing it, clears the card and Maya says so,
 * with nobody touching the screen. Wired the way the app's ChatSession builds it
 * (one clock shared by the registry and the controller, a long-lived scope), on virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatExpiryTimerTest {
    private class GatedTool : CompanionTool {
        override val name = ToolNames.ADD_CALENDAR_EVENT
        override val description = "calendar"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("done")
        }
    }

    private val tool = GatedTool()

    /** Same shape as ChatSession: ToolRegistry(tools, clock, scope) + ChatController(clock, expiryScope = scope). */
    private fun TestScope.session(scope: CoroutineScope): Pair<ToolRegistry, ChatController> {
        val clock = { testScheduler.currentTime }
        val registry = ToolRegistry(listOf(tool), clock = clock, expiryScope = scope)
        val c =
            ChatController(
                tools = registry,
                parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
                systemPrompt = "test persona",
                clock = clock,
                expiryScope = scope,
            )
        return registry to c
    }

    private fun ChatController.card() = state.value.pending as? PendingAction.Confirm

    private fun ChatController.lastMaya() =
        state.value.messages
            .last { !it.fromUser }
            .text

    @Test fun unansweredCardExpiresOnItsOwnAtTwoMinutes() =
        runTest {
            val (registry, c) = session(backgroundScope)
            c.send("add dentist to my calendar tomorrow at 3pm")
            val req = c.card()!!.request!!
            assertEquals(ApprovalRequest.TTL_MILLIS, req.expiresAtMillis - req.createdAtMillis)
            advanceTimeBy(req.expiresAtMillis - testScheduler.currentTime - 1)
            runCurrent()
            assertTrue("still shown just before 2 minutes", c.card() != null)
            advanceTimeBy(2)
            runCurrent()
            advanceTimeBy(10_000) // let Maya's reply stream out
            assertNull("gone at 2 minutes, no tap needed", c.card())
            assertTrue(c.lastMaya(), c.lastMaya().contains("didn't hear back"))
            assertNull("counts as denied in the registry", registry.approve(req.id))
            assertEquals("a late Allow does nothing", "", c.respondToConfirmation(true))
            assertTrue(tool.calls.isEmpty())
        }

    @Test fun answeringInTimeCancelsTheTimer() =
        runTest {
            val (_, c) = session(backgroundScope)
            c.send("add dentist to my calendar tomorrow at 3pm")
            advanceTimeBy(60_000)
            c.respondToConfirmation(true)
            assertEquals(1, tool.calls.size)
            val before = c.state.value.messages.size
            advanceTimeBy(5 * 60_000)
            runCurrent()
            assertEquals("no late 'expired' line", before, c.state.value.messages.size)
            assertFalse(c.lastMaya().contains("didn't hear back"))
        }

    @Test fun notNowCancelsTheTimer() =
        runTest {
            val (_, c) = session(backgroundScope)
            c.send("add dentist to my calendar tomorrow at 3pm")
            c.respondToConfirmation(false)
            val before = c.state.value.messages.size
            advanceTimeBy(5 * 60_000)
            runCurrent()
            assertEquals(before, c.state.value.messages.size)
            assertTrue(tool.calls.isEmpty())
        }

    @Test fun aNewCardGetsItsOwnFullWindow() =
        runTest {
            val (_, c) = session(backgroundScope)
            c.send("add dentist to my calendar tomorrow at 3pm")
            advanceTimeBy(90_000)
            c.send("never mind") // dismisses the first card
            c.send("add gym to my calendar tomorrow at 7am")
            val second = c.card()!!.request!!
            advanceTimeBy(60_000) // first card's 2 minutes are over, the second's aren't
            runCurrent()
            assertEquals(second.id, c.card()?.request?.id)
            advanceTimeBy(61_000)
            runCurrent()
            advanceTimeBy(10_000)
            assertNull(c.card())
        }

    @Test fun worksOnAnImmediateDispatcherLikeTheAppsMainScope() =
        runTest {
            // ChatSession uses SupervisorJob() + Dispatchers.Main.immediate; Unconfined is the test equivalent.
            val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
            val (_, c) = session(scope)
            scope.launch { c.send("add dentist to my calendar tomorrow at 3pm") }
            runCurrent()
            advanceTimeBy(10_000)
            assertTrue(c.card() != null)
            advanceTimeBy(ApprovalRequest.TTL_MILLIS)
            runCurrent()
            assertNull(c.card())
            assertTrue(c.lastMaya(), c.lastMaya().contains("didn't hear back"))
            scope.cancel()
        }

    @Test fun withoutAnExpiryScopeNothingChanges() =
        runTest {
            val clock = { testScheduler.currentTime }
            val c = ChatController(ToolRegistry(listOf(tool), clock = clock), systemPrompt = "p", clock = clock)
            c.send("add dentist to my calendar tomorrow at 3pm")
            advanceTimeBy(10 * 60_000)
            runCurrent()
            assertTrue("caller must call expirePendingIfStale() itself", c.card() != null)
        }
}
