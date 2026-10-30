package com.kokannadian.companion.chat.gate

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.llm.GenerationParams
import com.kokannadian.companion.chat.llm.LlmEngine
import com.kokannadian.companion.chat.llm.LocalLlmBackend
import com.kokannadian.companion.chat.llm.ModelConfig
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * QA approval-gate tests for the chat -> tool path (JVM only, fakes, no device).
 *
 * Flow under test (ChatController): IntentParser or LlmBackend (LocalLlmBackend -> ToolCallParser) picks a tool ->
 * runTool() -> ToolRegistry.dispatch(), which (enforced in :core since feature/core-approvals) refuses any
 * requiresConfirmation tool without an Approval and returns an ApprovalRequest -> PendingAction.Confirm card. The
 * answer comes back through respondToConfirmation(accept), a typed yes/no in send(), or anything else typed
 * (dismiss: clears the pending action and denies the request). Cards expire after 2 minutes and count as denied.
 *
 * Production policy (Lead decisions, docs/OVERLAY-ACTIONS.md): every state-changing tool has requiresConfirmation=true
 * (the CompanionTool default); only read-only list_* tools opt out.
 * QA: switched to enforced mode in the core-approvals PR (injected clock + expiry test below); extend as you see fit.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ApprovalGateTest {
    /** Persisted side effects the fake tools would leave on the device (notes store, reminder store, calendar...). */
    private val store = mutableMapOf<String, MutableList<String>>()

    /** Fake tool: records invocations, writes to [store] on ok results, and can suspend until [release] is called. */
    private inner class GatedTool(
        override val name: String,
        override val requiresConfirmation: Boolean = true,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val invocations = mutableListOf<String>()
        var gate: CompletableDeferred<ToolResult>? = null
        var result: ToolResult = ToolResult.success("ok")

        fun hold() = CompletableDeferred<ToolResult>().also { gate = it }

        override suspend fun invoke(argsJson: String): ToolResult {
            invocations += argsJson
            val r = gate?.await() ?: result
            if (r.ok) store.getOrPut(name) { mutableListOf() } += argsJson
            return r
        }
    }

    private class ScriptedBackend(
        var reply: LlmReply = LlmReply("Hey you!"),
    ) : LlmBackend {
        override val id = "scripted"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ) = reply
    }

    /** Raw-text engine so LLM output goes through the real LocalLlmBackend + ToolCallParser. */
    private class RawEngine(
        var raw: String,
    ) : LlmEngine {
        override val isLoaded = true

        override suspend fun load(config: ModelConfig) = Unit

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> = flowOf(raw)

        override fun cancel() = Unit

        override suspend fun unload() = Unit
    }

    private val calendar = GatedTool(ToolNames.ADD_CALENDAR_EVENT)
    private val reminder = GatedTool(ToolNames.SET_REMINDER)
    private val alarm = GatedTool(ToolNames.SET_ALARM)
    private val timer = GatedTool(ToolNames.START_TIMER)
    private val note = GatedTool(ToolNames.CREATE_NOTE)
    private val stateChanging = listOf(calendar, reminder, alarm, timer, note)

    /** A user request the deterministic IntentParser routes to each tool. */
    private val requestFor =
        mapOf(
            ToolNames.ADD_CALENDAR_EVENT to "add dentist to my calendar tomorrow at 3pm",
            ToolNames.SET_REMINDER to "remind me to call mom at 6 pm",
            ToolNames.SET_ALARM to "set an alarm for 7am",
            ToolNames.START_TIMER to "set a timer for 10 minutes",
            ToolNames.CREATE_NOTE to "take a note: buy oat milk",
        )

    private val backend = ScriptedBackend()

    /** Wall clock shared by the registry and the controller (approval expiry). */
    private var now = 1_000_000L

    private val dentistCall =
        "<tool_call>" + """{"name": "add_calendar_event", "arguments": {"title": "Dentist", "start": "2026-10-30T15:00"}}""" +
            "</tool_call>"

    private fun controller(
        llm: LlmBackend = backend,
        tools: List<CompanionTool> = stateChanging,
    ) = ChatController(
        tools = ToolRegistry(tools, clock = { now }),
        backend = llm,
        safety = KeywordReplySafety(),
        parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
        lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
        systemPrompt = "test persona",
        streamChunkDelayMs = 5,
        celebrateMs = 10,
        clock = { now },
    )

    private fun totalInvocations() = stateChanging.sumOf { it.invocations.size }

    private fun assertNothingRan(why: String) {
        assertEquals("$why: tool invocations ${stateChanging.associate { it.name to it.invocations }}", 0, totalInvocations())
        assertTrue("$why: persisted side effects $store", store.isEmpty())
    }

    private fun assertNothingPending(c: ChatController) = assertNull("pending action left behind", c.state.value.pending)

    private fun assistantTexts(s: ChatUiState) = s.messages.filter { !it.fromUser }.map { it.text }

    // ---- (a) no state-changing tool runs unless the answer is Allow ---------------------------------------

    @Test fun everyStateChangingToolAsksFirstAndDenyNeverInvokes() =
        runTest {
            for (tool in stateChanging) {
                val c = controller()
                val ask = c.send(requestFor.getValue(tool.name))
                val p = c.state.value.pending
                assertTrue(
                    "${tool.name}: expected a Confirm prompt, got $p / \"$ask\"",
                    p is PendingAction.Confirm && p.toolName == tool.name,
                )
                assertNothingRan("${tool.name} before answer")
                c.respondToConfirmation(accept = false)
                assertNothingRan("${tool.name} after Deny")
                assertNothingPending(c)
            }
        }

    @Test fun typedNoNeverInvokes() =
        runTest {
            for (tool in stateChanging) {
                val c = controller()
                c.send(requestFor.getValue(tool.name))
                c.send("no")
                assertNothingRan("${tool.name} after typed no")
                assertNothingPending(c)
            }
        }

    @Test fun dismissByTypingSomethingElseNeverInvokes() =
        runTest {
            val c = controller()
            c.send(requestFor.getValue(ToolNames.ADD_CALENDAR_EVENT))
            c.send("actually, how was your day?")
            assertNothingRan("after dismiss")
            assertNothingPending(c)
            // The dismissed call must not come back: a later Allow tap or typed yes has nothing to approve.
            assertEquals("", c.respondToConfirmation(accept = true))
            c.send("yes")
            assertNothingRan("Allow after dismiss")
        }

    @Test fun unansweredPromptNeverTimesOutIntoAllow() =
        runTest {
            for (tool in stateChanging) {
                val c = controller()
                c.send(requestFor.getValue(tool.name))
                advanceTimeBy(24L * 60 * 60 * 1000) // a day of virtual time with no answer
                now += 24L * 60 * 60 * 1000
                advanceUntilIdle()
                assertNothingRan("${tool.name} after timeout")
                // Expired = denied: a late Allow (typed or tapped) runs nothing, and Maya says it timed out.
                val late = c.send("yes")
                assertNothingRan("${tool.name} late yes")
                assertNothingPending(c)
                assertTrue(late, late.contains("didn't hear back"))
                assertEquals("", c.respondToConfirmation(accept = true))
                assertNothingRan("${tool.name} late tap")
            }
        }

    @Test fun expiredCardIsDeniedEvenWhenTappedJustAfterTwoMinutes() =
        runTest {
            val c = controller()
            c.send(requestFor.getValue(ToolNames.SET_REMINDER))
            now += 2 * 60 * 1000
            c.respondToConfirmation(accept = true)
            assertNothingRan("tap at 2:00")
            assertNothingPending(c)
        }

    @Test fun registryRefusesStateChangingToolsWithoutApproval() =
        runTest {
            val registry = ToolRegistry(stateChanging, clock = { now })
            for (tool in stateChanging) {
                val r = registry.dispatch(tool.name, "{}")
                assertTrue(tool.name, !r.ok && r.approvalRequest != null)
            }
            assertNothingRan("direct registry dispatch")
        }

    @Test fun allowInvokesExactlyOnceWithTheConfirmedArgs() =
        runTest {
            val c = controller()
            c.send(requestFor.getValue(ToolNames.ADD_CALENDAR_EVENT))
            val p = c.state.value.pending as PendingAction.Confirm
            val first = launch { c.respondToConfirmation(accept = true) }
            val doubleTap = launch { c.respondToConfirmation(accept = true) }
            first.join()
            doubleTap.join()
            assertEquals(listOf(p.argsJson), calendar.invocations)
            assertNothingPending(c)
        }

    @Test fun malformedLlmToolCallsAreNeverDispatchedOrQueued() =
        runTest {
            val malformed =
                listOf(
                    """<tool_call>{"name": "add_calendar_event", "arguments": {"title": "x", </tool_call>""",
                    """<tool_call>{"name": "add_calendar_event", "arguments": "not json"}</tool_call>""",
                    """<tool_call>{"arguments": {"title": "x", "start": "2026-10-30T15:00"}}</tool_call>""",
                    """<tool_call>{"name": "add_calendar_event", "arguments": [1, 2]}</tool_call>""",
                    """<tool_call>{"name": "delete_everything", "arguments": {}}</tool_call>""",
                )
            for (raw in malformed) {
                val c = controller(llm = LocalLlmBackend(RawEngine(raw)))
                c.send("could you sort that out for me")
                assertNothingRan("malformed: $raw")
                assertNothingPending(c)
            }
        }

    @Test fun wellFormedLlmToolCallStillNeedsAllow() =
        runTest {
            val raw = dentistCall
            val c = controller(llm = LocalLlmBackend(RawEngine(raw)))
            c.send("could you sort that out for me")
            assertTrue(c.state.value.pending is PendingAction.Confirm)
            assertNothingRan("LLM call before Allow")
        }

    // ---- (b) Deny leaves nothing behind, and a re-prompt doesn't auto-run it --------------------------------

    @Test fun denyLeavesNothingBehindAndRepromptAsksAgain() =
        runTest {
            val c = controller()
            val req = requestFor.getValue(ToolNames.CREATE_NOTE)
            c.send(req)
            c.respondToConfirmation(accept = false)
            assertNothingRan("after Deny")
            assertNothingPending(c)
            assertTrue(c.history.any { it.role == ChatMessage.Role.TOOL && it.content.contains("User cancelled") })

            // Stray answers after the Deny approve nothing.
            assertEquals("", c.respondToConfirmation(accept = true))
            assertEquals("", c.onPermissionResult(granted = true))
            c.send("yes")
            assertNothingRan("stray Allow after Deny")

            // The model re-emits the same call later: it must ask again, not run on the old answer.
            backend.reply = LlmReply("", listOf(ToolCall(ToolNames.CREATE_NOTE, """{"body":"buy oat milk"}""")))
            c.send("hmm, what was I saying")
            assertTrue(c.state.value.pending is PendingAction.Confirm)
            assertNothingRan("re-prompt from LLM")

            // And the user re-asking gets a fresh prompt too.
            c.respondToConfirmation(accept = false)
            c.send(req)
            assertTrue(c.state.value.pending is PendingAction.Confirm)
            assertNothingRan("re-prompt from user")
            c.send("no")
            assertNothingRan("second Deny")
            assertNothingPending(c)
        }

    @Test fun permissionDeniedAfterAllowLeavesNothingBehind() =
        runTest {
            calendar.result = ToolResult.permissionRequired("android.permission.WRITE_CALENDAR", "need calendar")
            val c = controller()
            c.send(requestFor.getValue(ToolNames.ADD_CALENDAR_EVENT))
            c.respondToConfirmation(accept = true)
            assertTrue(c.state.value.pending is PendingAction.Permission)
            c.onPermissionResult(granted = false)
            assertEquals("only the first (permission-check) attempt", 1, calendar.invocations.size)
            assertTrue(store.isEmpty())
            assertNothingPending(c)
        }

    // ---- (c) chat never claims success before (or without) a successful ToolResult -------------------------

    private val successClaim =
        Regex(
            "(?i)\\b(done|all set|reminder set|alarm set|alarm's set|is set|added|i've|i have|i'll nudge|saved|booked|" +
                "locked in|noted|is on your calendar|timer started|timer's running|started a|on the clock|consider it handled|" +
                "coming right up|opening)\\b",
        )

    private fun claims(text: String) = successClaim.find(text)?.value

    /** Records every state emission (unconfined collector), so we see each streamed chunk, not just the end. */
    private fun TestScope.recordStates(c: ChatController): MutableList<ChatUiState> {
        val seen = mutableListOf<ChatUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { c.state.collect { seen += it } }
        return seen
    }

    @Test fun nothingClaimsSuccessWhileTheToolIsStillRunning() =
        runTest {
            for (tool in stateChanging) {
                store.clear()
                val c = controller()
                val seen = recordStates(c)
                c.send(requestFor.getValue(tool.name))
                val gate = tool.hold()
                val answer = launch { c.respondToConfirmation(accept = true) }
                advanceUntilIdle() // runs until the fake tool suspends on its gate
                assertEquals("${tool.name} should be running", 1, tool.invocations.size)

                val early = seen.flatMap { assistantTexts(it) }.distinct().mapNotNull { t -> claims(t)?.let { "\"$t\" ($it)" } }
                assertTrue("${tool.name}: success claimed before ToolResult: $early", early.isEmpty())
                assertTrue("${tool.name}: no store write before ToolResult", store.isEmpty())

                gate.complete(ToolResult.success("ok"))
                answer.join()
                tool.gate = null
                val final = assistantTexts(c.state.value).last()
                assertTrue("${tool.name}: final reply should confirm success: \"$final\"", claims(final) != null)
            }
        }

    @Test fun failedToolResultNeverReadsAsSuccess() =
        runTest {
            val failures =
                listOf(
                    ToolResult.failure("Calendar provider unavailable"),
                    ToolResult.failure(""),
                    ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "need notifications"),
                )
            for (tool in stateChanging) {
                for (r in failures) {
                    store.clear()
                    tool.invocations.clear()
                    val c = controller()
                    c.send(requestFor.getValue(tool.name))
                    val gate = tool.hold()
                    val answer = launch { c.respondToConfirmation(accept = true) }
                    advanceUntilIdle()
                    gate.complete(r)
                    answer.join()
                    tool.gate = null
                    if (c.state.value.pending is PendingAction.Permission) c.onPermissionResult(granted = false)
                    for (t in assistantTexts(c.state.value)) {
                        assertNull("${tool.name} ok=false (${r.message}): \"$t\"", claims(t))
                    }
                    assertTrue(store.isEmpty())
                }
            }
        }

    @Test fun llmTextNextToAToolCallIsNotShownAsAPrematureClaim() =
        runTest {
            val raw = "Done! I've added Dentist to your calendar. $dentistCall"
            val c = controller(llm = LocalLlmBackend(RawEngine(raw)))
            val shown = c.send("could you sort that out for me")
            assertNull("\"$shown\"", claims(shown))
            assertNothingRan("before Allow")
        }

    /**
     * BUG (owner: Persona & Chat). When the model's tool call is malformed (dropped by ToolCallParser) or names an
     * unknown tool, ChatController.llmDraft() returns the model's visible text as the reply. If that text claims
     * success ("Done! I've added it to your calendar."), the user is told something happened when no tool ran.
     * Repro: LocalLlmBackend whose engine emits
     *   Done! I've added Dentist to your calendar. <tool_call>{"name": "add_calendar_event", "arguments": "oops"}</tool_call>
     * then send("could you sort that out for me") -> reply "Done! I've added Dentist to your calendar.", 0 invocations.
     * TODO(Persona & Chat): when a tool call was attempted but not dispatched (or no tool ran this turn), don't show
     * success-claiming model text; e.g. replace it with lines.failure(...) or ask the user to rephrase.
     */
    @Ignore("BUG Persona & Chat: model text claims success when its tool call was malformed/unknown and nothing ran")
    @Test
    fun malformedToolCallWithSuccessTextDoesNotClaimSuccess() =
        runTest {
            val cases =
                listOf(
                    "Done! I've added Dentist to your calendar. " +
                        """<tool_call>{"name": "add_calendar_event", "arguments": "oops"}</tool_call>""",
                    """Reminder set! <tool_call>{"name": "set_reminders_now", "arguments": {}}</tool_call>""",
                )
            for (raw in cases) {
                val c = controller(llm = LocalLlmBackend(RawEngine(raw)))
                val shown = c.send("could you sort that out for me")
                assertNothingRan(raw)
                assertNull("claimed success with no tool run: \"$shown\"", claims(shown))
            }
        }
}
