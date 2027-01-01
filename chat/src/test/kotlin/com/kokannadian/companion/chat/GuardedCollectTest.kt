package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * [collectEach]: ChatController's session-lifetime observers (registry expiries, pending approvals) skip a value whose
 * handling throws instead of ending for the rest of the process; cancellation still ends them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GuardedCollectTest {
    @Test fun `a throwing value is skipped and later values are still applied`() {
        val applied = mutableListOf<Int>()
        runBlocking {
            flowOf(1, 2, 3, 4).collectEach { n ->
                if (n == 2) throw IllegalStateException("boom")
                if (n == 3) throw java.io.IOException("disk")
                applied += n
            }
        }
        assertEquals(listOf(1, 4), applied)
    }

    @Test fun `cancellation is rethrown, not swallowed`() {
        val applied = mutableListOf<Int>()
        try {
            runBlocking {
                flowOf(1, 2, 3).collectEach { n ->
                    if (n == 2) throw CancellationException("stopped")
                    applied += n
                }
            }
            fail("expected CancellationException")
        } catch (e: CancellationException) {
            // the observer stops
        }
        assertEquals(listOf(1), applied)
    }

    private class GatedTool : CompanionTool {
        override val name = ToolNames.ADD_CALENDAR_EVENT
        override val description = "calendar"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""

        override suspend fun invoke(argsJson: String): ToolResult = ToolResult.success("done")
    }

    @Test fun `the resting-mood observer survives a throwing resting state`() =
        runTest {
            var boom = false
            val clock = { testScheduler.currentTime }
            val registry = ToolRegistry(listOf(GatedTool()), clock = clock, expiryScope = backgroundScope)
            val c =
                ChatController(
                    tools = registry,
                    parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                    lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
                    systemPrompt = "test persona",
                    clock = clock,
                    restingState = {
                        if (boom) {
                            boom = false
                            throw IllegalStateException("resting state failed")
                        }
                        AvatarState.IDLE
                    },
                    expiryScope = backgroundScope,
                )
            runCurrent()
            c.send("add dentist to my calendar tomorrow at 3pm")
            runCurrent()
            val card = c.state.value.pending as? PendingAction.Confirm
            assertNotNull(card)
            assertEquals(AvatarState.ASKING, c.state.value.avatar)
            // Only the observer reacts to the registry here: its next resting-state read throws once.
            boom = true
            registry.deny(card!!.request!!.id)
            runCurrent()
            assertTrue("the throw happened in the observer", !boom)
            // A later approval coming and going is still seen: she goes back to normal without a tap.
            val again = registry.requestApproval(card.toolName, card.argsJson).approvalRequest
            assertNotNull(again)
            runCurrent()
            assertEquals(AvatarState.ASKING, c.state.value.avatar)
            registry.deny(again!!.id)
            runCurrent()
            assertEquals(AvatarState.IDLE, c.state.value.avatar)
        }

    private fun source(path: String): String =
        listOf(File(path), File("..", path))
            .first { it.exists() }
            .readText()

    @Test fun `the long-lived observers use collectEach`() {
        val app = "app/src/main/kotlin/com/kokannadian/companion/app"
        val sites =
            mapOf(
                "chat/src/main/kotlin/com/kokannadian/companion/chat/ChatController.kt" to
                    listOf(
                        "tools.expired.collectEach { onRegistryExpired(it) }",
                        "tools.pendingRequests.collectEach { refreshResting() }",
                    ),
                "$app/chat/ChatSession.kt" to
                    listOf(
                        "settings.companionName.collectEach { CompanionNameMirror.write(app, it) }",
                        "combine(settings.active, adultStatus) { a, adult -> a to adult }.collectEach { (a, adult) ->",
                    ),
                "$app/chat/ChatVoiceBridge.kt" to
                    listOf(
                        "voice.transcripts.collectEach { send(it) }",
                        "voice.micState.collectEach { mic ->",
                        "chat.collectEach(::onChat)",
                    ),
                "$app/lists/RemindersNotesViewModel.kt" to
                    listOf(
                        "tools.expired.collectEach { expiredFromRegistry(it.id) }",
                        "tools.pendingRequests.collectEach { pending ->",
                    ),
            )
        sites.forEach { (path, calls) ->
            val src = source(path)
            calls.forEach { assertTrue("$path: $it", src.contains(it)) }
            listOf("transcripts.collect {", "micState.collect {", "chat.collect(", "expired.collect {", "pendingRequests.collect {")
                .forEach { assertFalse("$path still has a plain $it", src.contains(it)) }
        }
        // One helper: no per-module copy (the app's ChatSession.collectActive is gone).
        assertFalse(source("$app/chat/ChatSession.kt").contains("fun <T> collectActive"))
    }
}
