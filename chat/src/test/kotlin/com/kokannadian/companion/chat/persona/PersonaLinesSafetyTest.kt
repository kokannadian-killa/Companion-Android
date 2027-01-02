package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.chat.persona.ToolResultSamples.ok
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.Locale

/** Every scripted persona line (all variants, flirty and plain) must pass the safety layer unchanged. */
class PersonaLinesSafetyTest {
    private val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)
    private val safety = KeywordReplySafety()
    private val denylist = File("src/test/resources/pg13/denylist.txt").takeIf { it.exists() }?.readLines()
        ?.map { it.trim() }?.filter { it.isNotEmpty() && !it.startsWith("#") }?.map { Regex("\\b(?:$it)\\b", RegexOption.IGNORE_CASE) }
        .orEmpty()

    private val args = mapOf(
        ToolNames.SET_REMINDER to """{"text":"call mom","at":"2026-10-29T18:00"}""",
        ToolNames.SET_ALARM to """{"hour":7,"minute":30,"label":"gym"}""",
        ToolNames.START_TIMER to """{"seconds":600,"label":"pasta"}""",
        ToolNames.ADD_CALENDAR_EVENT to """{"title":"Dentist","start":"2026-10-30T15:00","end":"2026-10-30T16:00","location":"Main St"}""",
        ToolNames.CREATE_NOTE to """{"title":"Gift ideas","body":"scarf"}""",
        ToolNames.OPEN_APP to """{"app_name":"Spotify"}""",
    )

    private fun allLines(): List<String> = buildList {
        for ((tool, a) in args) for (v in 0 until 6) {
            add(lines.success(tool, a, ok(tool), v, flirty = true, confirmedAdult = true)); add(lines.success(tool, a, ok(tool), v, flirty = false))
            add(lines.failure(tool, "Something broke", v))
        }
        // Inexact set_reminder appends INEXACT_REMINDER_CAVEAT (timing + Settings how-to); scan those too.
        val inexact = com.kokannadian.companion.core.tools.ToolResult.success(
            "Reminder set.",
            """{"exact":false}""",
        )
        val reminderArgs = args.getValue(ToolNames.SET_REMINDER)
        for (v in 0 until 6) {
            add(lines.success(ToolNames.SET_REMINDER, reminderArgs, inexact, v, flirty = true, confirmedAdult = true))
            add(lines.success(ToolNames.SET_REMINDER, reminderArgs, inexact, v, flirty = false))
        }
        add(PersonaLines.INEXACT_REMINDER_CAVEAT)
        for ((tool, a) in args) add(lines.confirmPrompt(tool, a))
        add(lines.confirmPrompt("mystery_tool", "{}"))
        for (v in 0 until 4) add(lines.cancelled(v))
        for (v in 0 until 4) add(lines.notDoneYet(v))
        for (v in 0 until 4) add(lines.toolCallFailed(v))
        listOf("android.permission.POST_NOTIFICATIONS", "android.permission.WRITE_CALENDAR", "android.permission.SCHEDULE_EXACT_ALARM", "x.y")
            .forEach { add(lines.permissionPrompt(it)) }
        add(lines.permissionDenied())
        listOf(ToolNames.SET_REMINDER to "at", ToolNames.SET_REMINDER to "text", ToolNames.SET_ALARM to "time",
            ToolNames.START_TIMER to "seconds", ToolNames.ADD_CALENDAR_EVENT to "start", ToolNames.CREATE_NOTE to "body",
            ToolNames.OPEN_APP to "app_name", ToolNames.CANCEL_REMINDER to "text",
            ToolNames.DELETE_NOTE to "text").forEach { (t, m) -> add(lines.askFor(t, m)) }
    }

    @Test fun everyLinePassesSafetyAndDenylist() {
        val all = allLines()
        assertTrue(all.size > 50)
        for (l in all) {
            assertTrue("blank line", l.isNotBlank())
            assertEquals(l, SafetyVerdict.Allow, safety.review("ok", l))
            denylist.forEach { assertFalse("$l matches ${it.pattern}", it.containsMatchIn(l)) }
        }
    }

    @Test fun confirmationLinePassesSafetyAndNamesTheEvent() {
        val p = lines.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, args.getValue(ToolNames.ADD_CALENDAR_EVENT))
        assertEquals(SafetyVerdict.Allow, safety.review("add dentist to my calendar tomorrow at 3pm", p))
        assertTrue(p, p.contains("Dentist") && p.contains("?"))
    }

    /** Only success lines (picked from an ok ToolResult) may read as "it happened". */
    @Test fun onlySuccessLinesClaimAnActionHappened() {
        val inexact = com.kokannadian.companion.core.tools.ToolResult.success("Reminder set.", """{"exact":false}""")
        val success = buildSet {
            for ((tool, a) in args) for (v in 0 until 6) {
                add(lines.success(tool, a, ok(tool), v, true, confirmedAdult = true)); add(lines.success(tool, a, ok(tool), v, false))
            }
            // Inexact reminder success lines (with INEXACT_REMINDER_CAVEAT) are still success/done.
            val reminderArgs = args.getValue(ToolNames.SET_REMINDER)
            for (v in 0 until 6) {
                add(lines.success(ToolNames.SET_REMINDER, reminderArgs, inexact, v, true, confirmedAdult = true))
                add(lines.success(ToolNames.SET_REMINDER, reminderArgs, inexact, v, false))
            }
        }
        for (l in allLines() - success) assertFalse("claims done: $l", com.kokannadian.companion.chat.ActionClaims.claimsDone(l))
        for ((tool, a) in args) {
            // Only DONE results must read as done: open_app/get_app/calendar only open a screen (ToolOutcome.OPENED_FOR_YOU).
            if (tool in ToolOutcome.OPENS_A_SCREEN) continue
            for (v in 0 until 2) {
                val l = lines.success(tool, a, ok(tool), v, flirty = false)
                assertTrue("success not detected: $l", com.kokannadian.companion.chat.ActionClaims.claimsDone(l))
            }
        }
    }

    @Test fun everyApprovalPromptIsAQuestionWithTapAllow() {
        for ((tool, a) in args) {
            val p = lines.confirmPrompt(tool, a)
            assertTrue(p, p.startsWith("Want me to") && p.contains("?") && p.contains("Tap Allow"))
        }
    }

    @Test fun plainPoolHasNoFlirtMarkers() {
        for ((tool, a) in args) for (v in 0 until 6) {
            val l = lines.success(tool, a, ok(tool), v, flirty = false)
            listOf("😉", "😘", "😏", "cutie", "babe", "darling", "handsome", "gorgeous", "wink").forEach {
                assertFalse("$l has $it", l.contains(it, ignoreCase = true))
            }
        }
    }
}
