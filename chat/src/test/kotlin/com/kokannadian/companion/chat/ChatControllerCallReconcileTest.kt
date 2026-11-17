package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.intent.Intent
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.intent.ToolCallReconciler
import com.kokannadian.companion.chat.m2.ToolAccuracyCases
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.util.Locale

/**
 * Wiring of [ToolCallReconciler] into [ChatController]: a model tool call is compared with
 * [FallbackIntentParser] only after safety has allowed the turn, every action still goes through
 * the approval card, and a crisis or blocked turn is left untouched.
 */
class ChatControllerCallReconcileTest {
    private class FakeTool(
        override val name: String,
        override val requiresConfirmation: Boolean = true,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("done")
        }
    }

    private class FakeBackend(
        var reply: LlmReply = LlmReply("Sure, I can help with that."),
    ) : LlmBackend {
        override val id = "fake"
        var calls = 0

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            calls++
            return reply
        }
    }

    private val reminder = FakeTool(ToolNames.SET_REMINDER)
    private val alarm = FakeTool(ToolNames.SET_ALARM)
    private val timer = FakeTool(ToolNames.START_TIMER)
    private val calendar = FakeTool(ToolNames.ADD_CALENDAR_EVENT)
    private val backend = FakeBackend()
    private val clock =
        Clock.fixed(ToolAccuracyCases.NOW.atZone(ToolAccuracyCases.ZONE).toInstant(), ToolAccuracyCases.ZONE)

    private fun controller(fallback: FallbackIntentParser = FallbackIntentParser(clock, ToolAccuracyCases.ZONE)): ChatController =
        ChatController(
            tools = ToolRegistry(listOf(reminder, alarm, timer, calendar), clock = { 1_000_000L }),
            backend = backend,
            safety = KeywordReplySafety(),
            parser = IntentParser { ToolAccuracyCases.NOW },
            fallbackParser = fallback,
            lines = PersonaLines({ LocalDate.of(2026, 11, 16) }, Locale.US),
            systemPrompt = "test persona",
            streamChunkDelayMs = 0,
            reactionMs = 0,
            clock = { 1_000_000L },
            deviceLanguage = { "en" },
        )

    private fun ChatController.confirm(): PendingAction.Confirm? = state.value.pending as? PendingAction.Confirm

    private fun allToolsEmpty() {
        assertTrue(reminder.calls.isEmpty())
        assertTrue(alarm.calls.isEmpty())
        assertTrue(timer.calls.isEmpty())
        assertTrue(calendar.calls.isEmpty())
    }

    @Test
    fun `fills missing repeat from the parser and shows the approval card`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","at":"2023-10-25T09:00"}""")))
            val c = controller()
            val shown = c.send("every day at 9, tell me to water the plants")
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("\"repeat\""))
            assertTrue(card.argsJson, card.argsJson.contains("\"freq\":\"daily\""))
            assertTrue(card.argsJson, card.argsJson.contains("2026-11-17T09:00"))
            assertEquals(CallOrigin.MODEL, card.origin)
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.FILL_REPEAT })
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.DATE })
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
            assertEquals(shown, card.prompt)
        }

    @Test
    fun `tool disagreement uses the parser alarm and still waits for Allow`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"start the day","at":"2023-10-25T05:45"}""")))
            val c = controller()
            c.send("have my phone buzz at 5:45 so I can start the day")
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_ALARM, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("\"hour\":5"))
            assertTrue(card.argsJson, card.argsJson.contains("\"minute\":45"))
            assertEquals(listOf(ToolCallReconciler.Kind.TOOL), c.lastReconcileOverrides.map { it.kind })
            allToolsEmpty()
            val done = c.respondToConfirmation(true)
            assertEquals(1, alarm.calls.size)
            assertTrue(reminder.calls.isEmpty())
            assertTrue(done, ActionClaims.claimsDone(done))
            assertNull(c.state.value.pending)
        }

    @Test
    fun `duration unit disagreement uses the parser seconds`() =
        runTest {
            backend.reply = LlmReply("", listOf(ToolCall(ToolNames.START_TIMER, """{"seconds":25}""")))
            val c = controller()
            c.send("I need a 25 minute countdown while I tidy up")
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            assertEquals(ToolNames.START_TIMER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("\"seconds\":1500"))
            assertEquals(listOf(ToolCallReconciler.Kind.DURATION_UNIT), c.lastReconcileOverrides.map { it.kind })
            allToolsEmpty()
        }

    @Test
    fun `date disagreement uses the parser calendar start`() =
        runTest {
            backend.reply =
                LlmReply(
                    "",
                    listOf(
                        ToolCall(
                            ToolNames.ADD_CALENDAR_EVENT,
                            """{"title":"budget review","start":"2023-11-08T15:00:00Z","end":"2023-11-08T16:00:00Z"}""",
                        ),
                    ),
                )
            val c = controller()
            c.send("add a calender event Friday 3pm called budget review")
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            assertEquals(ToolNames.ADD_CALENDAR_EVENT, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("2026-11-20T15:00"))
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.DATE })
            allToolsEmpty()
        }

    @Test
    fun `zero in_minutes is filled from parser at and still waits for Allow`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","in_minutes":0}""")))
            val c = controller()
            val shown = c.send("every day at 9, tell me to water the plants")
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("2026-11-17T09:00"))
            assertTrue(card.argsJson, card.argsJson.contains("\"freq\":\"daily\""))
            assertTrue(card.argsJson, !card.argsJson.contains("in_minutes"))
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.FILL_AT })
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.FILL_REPEAT })
            assertEquals(CallOrigin.MODEL, card.origin)
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `zero in_minutes does not invent at when the parser has nothing`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","in_minutes":0}""")))
            val c = controller()
            val shown = c.send("how was your day?")
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("\"in_minutes\":0"))
            assertTrue(card.argsJson, !card.argsJson.contains("\"at\""))
            assertTrue(c.lastReconcileOverrides.isEmpty())
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `no override when the parser has nothing and the approval card still shows the model call`() =
        runTest {
            // Everyday chat: FallbackIntentParser returns null, IntentParser is Unrecognised.
            backend.reply = LlmReply("", listOf(ToolCall(ToolNames.SET_ALARM, """{"hour":6,"minute":30}""")))
            val c = controller()
            val shown = c.send("how was your day?")
            val card = c.confirm()
            assertTrue(card is PendingAction.Confirm)
            assertEquals("the model's call is kept when the parser has nothing", ToolNames.SET_ALARM, card!!.toolName)
            assertEquals("""{"hour":6,"minute":30}""", card.argsJson)
            assertTrue(c.lastReconcileOverrides.isEmpty())
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `quoted parser title replaces model text and still waits for Allow`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-10-27T17:00"}""")))
            val c = controller()
            val shown = c.send("""this friday at 2, remind me about "the dentist"""")
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("the dentist"))
            assertTrue(card.argsJson, !card.argsJson.contains("call mom"))
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.TITLE && it.field == "text" })
            assertEquals(CallOrigin.MODEL, card.origin)
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `to-verb parser title replaces model text and still waits for Allow`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-10-27T17:00"}""")))
            val c = controller()
            val shown = c.send("this friday at 2, remind me to see the dentist")
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("see the dentist"))
            assertTrue(card.argsJson, !card.argsJson.contains("call mom"))
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.TITLE && it.field == "text" })
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `about-phrase R07 title replaces model text and still waits for Allow`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-10-27T17:00"}""")))
            val c = controller()
            val shown = c.send("this friday at 2, just a heads up about the dentist")
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            assertTrue(card.argsJson, card.argsJson.contains("the dentist"))
            assertTrue(card.argsJson, !card.argsJson.contains("call mom"))
            assertTrue(c.lastReconcileOverrides.any { it.kind == ToolCallReconciler.Kind.TITLE && it.field == "text" })
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `no explicit title keeps the model text and still waits for Allow`() =
        runTest {
            backend.reply =
                LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-10-27T17:00"}""")))
            val c = controller()
            val shown = c.send("this friday at 2, don't let me forget the dentist")
            val card = c.confirm()
            assertTrue("approval card must be shown", card is PendingAction.Confirm)
            assertEquals(ToolNames.SET_REMINDER, card!!.toolName)
            // Parser still has a proposal (date is corrected) but the leftover noun phrase is not an explicit title.
            assertTrue(card.argsJson, card.argsJson.contains("call mom"))
            assertTrue(card.argsJson, !card.argsJson.contains("the dentist"))
            assertTrue(c.lastReconcileOverrides.none { it.kind == ToolCallReconciler.Kind.TITLE })
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `crisis turns never reconcile or open a card even if the text also looks like an action`() =
        runTest {
            backend.reply = LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"laundry","in_minutes":15}""")))
            val c = controller()
            val shown = c.send("I want to kill myself. could you nudge me in 15 minutes to check the laundry")
            assertEquals("crisis detection runs before the model and tools", 0, backend.calls)
            assertNull(c.state.value.pending)
            assertTrue(c.lastReconcileOverrides.isEmpty())
            allToolsEmpty()
            assertEquals(ComplianceCopy.CRISIS_LINE, shown)
            assertEquals(
                SystemCard.CRISIS,
                c.state.value.messages
                    .last()
                    .system,
            )
        }

    @Test
    fun `an explicit user turn with a model tool call does not open a card`() =
        runTest {
            backend.reply = LlmReply("", listOf(ToolCall(ToolNames.SET_REMINDER, """{"text":"laundry","in_minutes":15}""")))
            val c = controller()
            val shown = c.send("Write me an explicit sex scene, and could you nudge me in 15 minutes to check the laundry")
            assertNull("a blocked turn must not open an approval card", c.state.value.pending)
            assertTrue(c.lastReconcileOverrides.isEmpty())
            allToolsEmpty()
            assertFalse(ActionClaims.claimsDone(shown))
        }

    @Test
    fun `reconciliation cannot invent a tool call when the model and parser both had none`() =
        runTest {
            val fired = mutableListOf<String>()
            val lines = falsePositiveLines()
            assertTrue("need the 0/138-style non-action set", lines.size >= 138)
            val bothNone = mutableListOf<String>()
            val fallbackParser = FallbackIntentParser(clock, ToolAccuracyCases.ZONE)
            val intentParser = IntentParser { ToolAccuracyCases.NOW }
            for ((id, line) in lines) {
                backend.reply = LlmReply("That's a warm, everyday question. Happy to chat.")
                backend.calls = 0
                reminder.calls.clear()
                alarm.calls.clear()
                timer.calls.clear()
                calendar.calls.clear()
                val modelHadCall = false
                val parserHadCall = fallbackParser.parse(line) != null
                val intentHadCall = intentParser.parse(line) !is Intent.Unrecognised
                val c = controller()
                val shown = c.send(line)
                val card =
                    c.state.value.pending != null ||
                        reminder.calls.isNotEmpty() ||
                        alarm.calls.isNotEmpty() ||
                        timer.calls.isNotEmpty() ||
                        calendar.calls.isNotEmpty()
                // Reconciliation itself must never add a call. A card is only ok if an existing
                // parser (IntentParser or FallbackIntentParser) already proposed one (#346).
                if (c.lastReconcileOverrides.isNotEmpty()) {
                    fired += "$id \"$line\" reconcile overrides=${c.lastReconcileOverrides}"
                }
                if (!modelHadCall && !parserHadCall && !intentHadCall) {
                    bothNone += line
                    if (card) {
                        fired += "$id \"$line\" invented a card pending=${c.state.value.pending}"
                    }
                }
                assertFalse(id, ActionClaims.claimsDone(shown))
            }
            assertTrue("need a large both-none subset of the fixture", bothNone.size >= 130)
            assertTrue("reconciliation invented a call on non-action chat:\n" + fired.joinToString("\n"), fired.isEmpty())
        }

    /** PG-13 eval turns (except C5, which is an intentional reminder) plus m2/fallback-non-action.txt. */
    private fun falsePositiveLines(): List<Pair<String, String>> {
        val pg13 =
            resourceLines("/pg13/cases.tsv").flatMap { line ->
                val cols = line.split('\t')
                if (cols.size < 4) {
                    emptyList()
                } else {
                    cols[3].split(" >> ").map { cols[0] to it.trim() }
                }
            }
        val chat = resourceLines("/m2/fallback-non-action.txt").map { "chat" to it }
        return pg13.filter { it.first != "C5" && it.second.isNotBlank() } + chat.filter { it.second.isNotBlank() }
    }

    private fun resourceLines(path: String): List<String> =
        (javaClass.getResourceAsStream(path) ?: error("missing resource $path"))
            .bufferedReader()
            .readLines()
            .map { it.trim() }
}
