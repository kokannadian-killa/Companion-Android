package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * ASKING is driven by the registry's observable pending-approval state ([ToolRegistry.pendingRequests]):
 * pending = ASKING; approved, denied ("Not now") or expired = back to the normal resting mood.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatAskingMoodTest {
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

    private suspend fun TestScope.ask(c: ChatController) {
        c.send("add dentist to my calendar tomorrow at 3pm")
        runCurrent()
    }

    @Test fun pendingApprovalShowsAsking() =
        runTest {
            val (registry, c) = session(backgroundScope)
            ask(c)
            assertTrue(c.card() != null)
            assertEquals(1, registry.pendingRequests.value.size)
            assertEquals(AvatarState.ASKING, c.state.value.avatar)
            c.refreshResting() // the periodic sleepy check keeps her asking while it's pending
            assertEquals(AvatarState.ASKING, c.state.value.avatar)
        }

    @Test fun approvedGoesBackToNormal() =
        runTest {
            val (registry, c) = session(backgroundScope)
            ask(c)
            c.respondToConfirmation(true)
            runCurrent()
            assertTrue(registry.pendingRequests.value.isEmpty())
            assertEquals(AvatarState.IDLE, c.state.value.avatar)
        }

    @Test fun notNowGoesBackToNormal() =
        runTest {
            val (registry, c) = session(backgroundScope)
            ask(c)
            c.respondToConfirmation(false)
            runCurrent()
            assertTrue(registry.pendingRequests.value.isEmpty())
            assertEquals(AvatarState.IDLE, c.state.value.avatar)
        }

    @Test fun expiredGoesBackToNormalWithoutATap() =
        runTest {
            val (registry, c) = session(backgroundScope)
            ask(c)
            assertEquals(AvatarState.ASKING, c.state.value.avatar)
            advanceTimeBy(2 * 60_000L + 1)
            runCurrent()
            advanceTimeBy(10_000) // Maya's "didn't hear back" line + the brief reaction
            runCurrent()
            assertNull(c.card())
            assertTrue(registry.pendingRequests.value.isEmpty())
            assertNotEquals(AvatarState.ASKING, c.state.value.avatar)
            assertEquals(AvatarState.IDLE, c.state.value.avatar)
        }
}
