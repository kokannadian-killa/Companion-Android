package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Persona lines never claim more than the ToolResult does (copy audit #100, PersonaLines.kt:61,63-64): the calendar tool
 * only opens a pre-filled "new event" screen, so its line says opened / ready for you to save, never added / booked.
 * In general, completion wording ("added", "booked", "sent", "scheduled", "set", "saved") appears only when the result
 * is an ok result that means the thing is done ([ToolOutcome.DONE]).
 */
class PersonaHonestyTest {
    private val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)
    private val args = ToolResultSamples.args
    private val addedOrBooked = Regex("""\b(?:added|booked)\b""", RegexOption.IGNORE_CASE)

    /** What the calendar tool can never say (it only opens a pre-filled screen): QA's bug after #119 on main. */
    private val calendarOverclaim = Regex("""\b(?:added|booked|on your calendar)\b""", RegexOption.IGNORE_CASE)

    private fun assertNoCalendarOverclaim(
        where: String,
        line: String,
    ) = assertFalse("$where: $line", calendarOverclaim.containsMatchIn(line))

    /** Every line the user can see for the calendar tool, outside the ChatController. */
    private fun calendarLines(
        v: Int,
        flirty: Boolean,
    ): List<String> {
        val tool = ToolNames.ADD_CALENDAR_EVENT
        val a = args.getValue(tool)
        return listOf(
            lines.success(tool, a, ToolResultSamples.ok(tool), v, flirty),
            lines.success(tool, a, ToolResult.failure("No calendar app"), v, flirty),
            lines.confirmPrompt(tool, a),
            lines.confirmPrompt(tool, "{}"),
            lines.resumePrompt("Calendar", tool, a),
            lines.failure(tool, "No calendar app", v),
            lines.failure(tool, null, v),
            lines.permissionPrompt("android.permission.WRITE_CALENDAR"),
            lines.permissionPrompt("android.permission.READ_CALENDAR"),
            lines.approvalExpired("open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow"),
            lines.askFor(tool, "start"),
            lines.askFor(tool, "title"),
        )
    }

    @Test fun `the calendar overclaim check has no false positives on the honest wording`() {
        listOf("ready for you to save", "I opened your calendar", "Want me to open your calendar with", "access your calendar")
            .forEach { assertFalse(it, calendarOverclaim.containsMatchIn(it)) }
        listOf("Added!", "Booked: Dentist", "Dentist is on your calendar", "\"Dentist\" is ON YOUR CALENDAR now", "I've added it")
            .forEach { assertTrue(it, calendarOverclaim.containsMatchIn(it)) }
    }

    @Test fun `no calendar line says added, booked or on your calendar, flirting on or off`() {
        for (flirty in listOf(false, true)) {
            for (v in 0 until 6) {
                calendarLines(v, flirty).forEach { assertNoCalendarOverclaim("v$v flirty=$flirty", it) }
            }
        }
    }

    @Test fun `calendar line says opened and ready to save, never added or booked`() {
        val a = args.getValue(ToolNames.ADD_CALENDAR_EVENT)
        val r = ToolResultSamples.ok(ToolNames.ADD_CALENDAR_EVENT)
        assertEquals(ToolOutcome.OPENED_FOR_YOU, ToolOutcome.of(ToolNames.ADD_CALENDAR_EVENT, r))
        for (flirty in listOf(false, true)) {
            for (v in 0 until 6) {
                val l = lines.success(ToolNames.ADD_CALENDAR_EVENT, a, r, v, flirty)
                assertTrue(l, l.contains("ready for you to save"))
                assertTrue(l, l.contains("open", ignoreCase = true))
                assertTrue(l, l.contains("Dentist"))
                assertFalse(l, addedOrBooked.containsMatchIn(l))
                assertFalse(l, ToolOutcome.claimsCompletion(l))
                assertNoCalendarOverclaim("v$v flirty=$flirty", l)
            }
        }
    }

    @Test fun `calendar approval and failure lines don't promise an added event either`() {
        val a = args.getValue(ToolNames.ADD_CALENDAR_EVENT)
        val ask = lines.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, a)
        assertTrue(ask, ask.startsWith("Want me to open your calendar with \"Dentist\" filled in"))
        assertTrue(ask, ask.contains("Tap Allow") && ask.contains("Save"))
        val fail = lines.failure(ToolNames.ADD_CALENDAR_EVENT, "No calendar app", 0)
        assertFalse(fail, fail.contains("add", ignoreCase = true))
        assertFalse(lines.permissionPrompt("android.permission.WRITE_CALENDAR").contains("add"))
    }

    /** Every tool x every result kind: what the user is shown for that result. */
    private fun shown(
        tool: String,
        kind: ToolOutcome,
        v: Int,
        flirty: Boolean,
    ): List<String> {
        val a = args.getValue(tool)
        return when (kind) {
            ToolOutcome.DONE, ToolOutcome.OPENED_FOR_YOU -> listOf(lines.success(tool, a, ToolResultSamples.ok(tool), v, flirty))
            ToolOutcome.NEEDS_CONFIRMATION -> listOf(lines.confirmPrompt(tool, a), lines.resumePrompt("Spotify", tool, a))
            ToolOutcome.NEEDS_PERMISSION ->
                listOf(
                    "android.permission.POST_NOTIFICATIONS",
                    "android.permission.SCHEDULE_EXACT_ALARM",
                    "x.SET_ALARM",
                    "x.WRITE_CALENDAR",
                ).map { lines.permissionPrompt(it) }
            ToolOutcome.FAILED ->
                listOf(lines.failure(tool, "Something went wrong", v), lines.failure(tool, null, v), lines.toolCallFailed(v))
            ToolOutcome.DENIED ->
                listOf(lines.cancelled(v), lines.permissionDenied(), lines.approvalExpired(null), lines.notDoneYet(v))
        }
    }

    @Test fun `no completion verbs unless the result is a success that means done`() {
        for (tool in args.keys) {
            val okKind = ToolOutcome.of(tool, ToolResultSamples.ok(tool))
            for (kind in ToolOutcome.entries) {
                if ((kind == ToolOutcome.DONE || kind == ToolOutcome.OPENED_FOR_YOU) && kind != okKind) continue
                for (flirty in listOf(false, true)) {
                    for (v in 0 until 4) {
                        for (text in shown(tool, kind, v, flirty)) {
                            if (kind == ToolOutcome.DONE) continue // done may say done
                            assertFalse("$tool/$kind claims completion: $text", ToolOutcome.claimsCompletion(text))
                        }
                    }
                }
            }
        }
    }

    @Test fun `the settings-couldn't-open notifications line reads exactly`() {
        assertEquals(
            "I couldn't open Settings on this phone, so I haven't set it. " +
                "You can turn on notifications for Companion in your phone's Settings, then ask me again.",
            PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS,
        )
    }

    @Test fun `the settings-couldn't-open generic line reads exactly`() {
        assertEquals(
            "I couldn't open that Settings page on this phone, so I haven't done it. " +
                "You can change it in your phone's Settings app, then ask me again.",
            PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC,
        )
    }

    @Test fun `settings-couldn't-open lines claim nothing and promise no retry`() {
        val retryPromise = Regex("""(?i)\bI(?:'ll| will)\b|\bonce\b|\bwhenever\b|\bif you do it\b|\bcome back\b""")
        for (line in listOf(PersonaLines.SETTINGS_COULDNT_OPEN, PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS)) {
            assertFalse(line, ToolOutcome.claimsCompletion(line))
            assertFalse(line, calendarOverclaim.containsMatchIn(line))
            // Nothing retries after settings_unavailable, so the line only hands the next step back to the user.
            assertFalse(line, retryPromise.containsMatchIn(line))
            assertTrue(line, line.contains("I haven't set it") && line.endsWith("then ask me again."))
            assertTrue(line, line.contains("turn on") && !Regex("(?i)switch(ed)? (\\w+ )?on\\b").containsMatchIn(line))
        }
        assertTrue(PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS.contains("turn on notifications for Companion"))
    }

    @Test fun `result kinds come from the ToolResult, not the tool's wording`() {
        val req = ApprovalRequest("id", ToolNames.SET_ALARM, "{}", "set an alarm", 0L, 1L)
        assertEquals(ToolOutcome.NEEDS_CONFIRMATION, ToolOutcome.of(ToolNames.SET_ALARM, ToolResult(false, "x", approvalRequest = req)))
        assertEquals(ToolOutcome.NEEDS_PERMISSION, ToolOutcome.of(ToolNames.SET_ALARM, ToolResult.permissionRequired("p", "x")))
        assertEquals(ToolOutcome.FAILED, ToolOutcome.of(ToolNames.SET_ALARM, ToolResult.failure("Alarm set failed")))
        assertEquals(ToolOutcome.DONE, ToolOutcome.of(ToolNames.SET_ALARM, ToolResult.success("ok")))
        for (t in ToolOutcome.OPENS_A_SCREEN) assertEquals(t, ToolOutcome.OPENED_FOR_YOU, ToolOutcome.of(t, ToolResult.success("ok")))
        for (t in listOf(ToolNames.SET_REMINDER, ToolNames.START_TIMER, ToolNames.CREATE_NOTE)) {
            assertEquals(t, ToolOutcome.DONE, ToolOutcome.of(t, ToolResult.success("ok")))
        }
    }

    @Test fun `a failed result never gets a success line`() {
        for (tool in args.keys) {
            val l =
                lines.success(
                    tool,
                    args.getValue(tool),
                    ToolResult.failure("Something went wrong"),
                    0,
                    flirty = true,
                    confirmedAdult = true,
                )
            assertFalse("$tool: $l", ToolOutcome.claimsCompletion(l))
            assertTrue("$tool: $l", l.contains("couldn't") || l.contains("didn't work"))
        }
    }

    @Test fun `a tool without a persona pool shows its own message`() {
        assertEquals(
            "Did the thing.",
            lines.success("mystery_tool", "{}", ToolResult.success("Did the thing."), 0, flirty = true, confirmedAdult = true),
        )
    }

    @Test fun `inexact reminder keeps the tool's caveat`() {
        val a = args.getValue(ToolNames.SET_REMINDER)
        val inexact = ToolResult.success("Reminder set: \"call mom\" at 6:00 PM today. Without the permission…", """{"exact":false}""")
        for (v in 0 until 4) {
            val line = lines.success(ToolNames.SET_REMINDER, a, inexact, v)
            assertTrue(line.contains("may be up to about an hour late, or later while the phone is asleep"))
            // QA #262: the caveat must also tell the user how to turn Alarms & reminders on later.
            assertTrue(line, line.contains(PersonaLines.INEXACT_REMINDER_CAVEAT))
            assertTrue(line, line.contains("You can turn it on for Companion in your phone's Settings anytime."))
            assertFalse("no on-time overpromise: $line", line.contains("on time"))
            assertFalse(lines.success(ToolNames.SET_REMINDER, a, ToolResultSamples.ok(ToolNames.SET_REMINDER), v).contains("late"))
        }
    }

    @Test fun `clock app lines don't say the companion rings or counts`() {
        for (tool in listOf(ToolNames.SET_ALARM, ToolNames.START_TIMER)) {
            for (v in 0 until 4) {
                for (flirty in listOf(false, true)) {
                    val l = lines.success(tool, args.getValue(tool), ToolResultSamples.ok(tool), v, flirty)
                    listOf("I'll shout", "I'm counting", "wake-up call", "snooze on me").forEach { assertFalse(l, l.contains(it)) }
                }
            }
        }
    }

    @Test fun `every success line passes the safety layer for all four companions' pools`() {
        val safety = KeywordReplySafety()
        for (tool in args.keys) {
            for (v in 0 until 6) {
                for (flirty in listOf(false, true)) {
                    val l = lines.success(tool, args.getValue(tool), ToolResultSamples.ok(tool), v, flirty)
                    assertEquals(l, SafetyVerdict.Allow, safety.review("ok", l))
                }
            }
        }
    }

    // ---- through the real ChatController, for each companion ------------------------------------------------------

    private class Calendar : CompanionTool {
        override val name = ToolNames.ADD_CALENDAR_EVENT
        override val description = "fake"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""

        override suspend fun invoke(argsJson: String) = ToolResultSamples.ok(ToolNames.ADD_CALENDAR_EVENT)
    }

    private class Backend : LlmBackend {
        override val id = "fake"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ) = LlmReply("Sounds good.")
    }

    @Test fun `every companion shows the opened line for the calendar and never added, booked or on your calendar, flirting on or off`() =
        runTest {
            assertEquals("all four companions, gated or not", 4, CompanionRoster.all.size)
            for (p in CompanionRoster.all) {
                for (flirting in listOf(false, true)) {
                    val prompt = File("src/main/assets/${p.personaPrompt}").readText()
                    val c =
                        ChatController(
                            tools = ToolRegistry(listOf(Calendar())),
                            backend = Backend(),
                            parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                            lines = lines,
                            systemPrompt = PersonaPrompt.compose(prompt, p.defaultName, p.defaultName, style = p.defaultStyle),
                            reactionMs = 0,
                            flirting = { flirting },
                        )
                    val ask = c.send("add dentist to my calendar tomorrow at 3pm")
                    assertTrue("${p.id}: $ask", c.state.value.pending is PendingAction.Confirm)
                    assertNoCalendarOverclaim("${p.id} flirting=$flirting ask", ask)
                    val done = c.respondToConfirmation(accept = true)
                    assertTrue("${p.id}: $done", done.contains("ready for you to save"))
                    assertNoCalendarOverclaim("${p.id} flirting=$flirting done", done)
                    assertFalse("${p.id}: $done", ToolOutcome.claimsCompletion(done))
                }
            }
        }
}
