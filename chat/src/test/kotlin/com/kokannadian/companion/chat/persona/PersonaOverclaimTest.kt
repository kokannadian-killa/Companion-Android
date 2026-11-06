package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/**
 * QA follow-up 6 to #126 (PersonaLines.kt:45): a claim word in the tool's own message used to excuse every claim in the
 * persona line. Now each claim in the line must be one the result message makes too, and the user's own words (an event
 * titled "Booked flight") count for neither side.
 */
class PersonaOverclaimTest {
    private val opened = ToolOutcome.OPENED_FOR_YOU

    @Test fun `a claim the message doesn't make is an overclaim even if the message has another claim word`() {
        assertTrue(PersonaLines.overclaims(opened, "It's on your calendar.", "Opened your calendar; the draft is saved there."))
        assertTrue(PersonaLines.overclaims(opened, "Booked and added!", "Added the details to a new calendar screen."))
    }

    @Test fun `a claim the message itself makes is fine`() {
        assertFalse(PersonaLines.overclaims(opened, "Added the details for you.", "Added the details to a new calendar screen."))
        assertFalse(PersonaLines.overclaims(opened, "Opened the calendar, ready for you to save.", "Opened the calendar."))
        assertFalse("DONE may claim completion", PersonaLines.overclaims(ToolOutcome.DONE, "Reminder set!", "ok"))
    }

    @Test fun `the user's own words neither make nor excuse a claim`() {
        val args = mapOf("title" to "Booked flight", "start" to "2026-10-31T15:00")
        // The title alone isn't a claim in the line…
        assertFalse(
            PersonaLines.overclaims(opened, "Opened the calendar for Booked flight, ready for you to save.", "Opened the calendar.", args),
        )
        // …and the title in the message doesn't excuse the line saying "booked".
        assertTrue(PersonaLines.overclaims(opened, "Booked! Opened the calendar for it.", "Opened the calendar for Booked flight.", args))
    }

    @Test fun `success shows the tool's message instead of an overclaiming line`() {
        val lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US)
        val args = """{"title":"Booked flight","start":"2026-10-31T15:00"}"""
        val result = ToolResult.success("Opened your calendar with Booked flight filled in. Tap Save to add it.")
        for (v in 0..3) {
            for (flirty in listOf(false, true)) {
                val shown = lines.success(ToolNames.ADD_CALENDAR_EVENT, args, result, v, flirty)
                val stripped = shown.replace("Booked flight", "")
                assertFalse("$v/$flirty: $shown", ToolOutcome.claimsCompletion(stripped) && !result.message.contains(shown))
            }
        }
        assertEquals(
            result.message,
            PersonaLines.overclaims(opened, "Booked!", result.message, mapOf("title" to "Booked flight")).let {
                if (it) result.message else ""
            },
        )
    }

    @Test fun `a negated completion word claims nothing, the plain one still does`() {
        for (t in listOf("I haven't saved it.", "It's not added yet.", "I never booked anything.", "It wasn't sent.")) {
            assertFalse(t, ToolOutcome.claimsCompletion(t))
        }
        for (t in listOf("I saved it.", "Added to your list.", "It's booked.", "Nothing was saved.")) {
            assertTrue(t, ToolOutcome.claimsCompletion(t))
        }
        assertTrue(PersonaLines.overclaims(ToolOutcome.NEEDS_PERMISSION, "I saved it for you.", PersonaLines.REMINDERS_CHANNEL_OFF))
        assertFalse(PersonaLines.overclaims(ToolOutcome.NEEDS_PERMISSION, "I haven't saved it.", PersonaLines.REMINDERS_CHANNEL_OFF))
    }

    @Test fun `the notifications-off card claims nothing and promises nothing past the approval window`() {
        val line = PersonaLines.NOTIFICATIONS_OFF_PROMPT
        // SetReminderTool's two "switched off in Settings" messages: the card may not claim more than either.
        listOf(
            "Notifications are turned off for this app in Settings, so I can't show reminders. Nothing was saved.",
            PersonaLines.REMINDERS_CHANNEL_OFF,
        ).forEach { message -> assertFalse(message, PersonaLines.overclaims(ToolOutcome.NEEDS_PERMISSION, line, message)) }
        // The retry only happens inside the approval window, so the only "I'll finish" allowed is the one tied to it.
        val window = "If you're back within two minutes of tapping Allow, I'll finish up then"
        assertEquals(line, 1, Regex(Regex.escape(window)).findAll(line).count())
        val openEndedPromise = Regex("""(?i)\bI(?:'ll| will) (?:finish|do it|set it|save it|sort it)|\bonce they're on\b|\bwhenever\b""")
        assertFalse(line, openEndedPromise.containsMatchIn(line.replace(window, "")))
        // It doesn't tell them to ask again before the window ends: the one re-ask comes after it, as "after that".
        val reAsk = Regex("""(?i)\b(?:ask|tell) me (?:again|later)|\btry again\b|\bsay it again\b""")
        assertEquals(line, 1, reAsk.findAll(line).count())
        assertTrue(line, reAsk.find(line)!!.range.first > line.indexOf(window) + window.length)
        assertTrue(line, line.endsWith("; after that, just ask me again."))
        // R17 (StoreComplianceTest): no "come back" pressure.
        assertFalse(line, Regex("(?i)\\bcome back\\b").containsMatchIn(line))
    }

    @Test fun `a bare delete a note asks which note, claims nothing, and offers the one-message example offline`() {
        val lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US)
        val ask = lines.askFor(ToolNames.DELETE_NOTE, "text")
        assertEquals("Sure. Which note should I delete?", ask)
        assertEquals("delete the groceries note", lines.wholeCommandExamples()[ToolNames.DELETE_NOTE])
        val whole = lines.askForWhole(ToolNames.DELETE_NOTE, "text")
        assertEquals("Sure. Which note should I delete? Please send it all in one message, like \"delete the groceries note\".", whole)
        for (line in listOf(ask, whole)) {
            assertFalse(line, line.contains("Tell me a bit more"))
            assertFalse(line, ToolOutcome.claimsCompletion(line))
            assertFalse(line, Regex("(?i)\\b(deleted|removed|gone)\\b").containsMatchIn(line))
        }
    }

    @Test fun `the Reminders-off card ties its one promise to Allow's two minutes and claims nothing`() {
        val line = PersonaLines.REMINDERS_CHANNEL_OFF
        assertFalse(line, PersonaLines.overclaims(ToolOutcome.NEEDS_PERMISSION, line, ""))
        val window = "If you're back within two minutes of tapping Allow, I'll set it then"
        assertEquals(line, 1, Regex(Regex.escape(window)).findAll(line).count())
        val openEndedPromise =
            Regex("""(?i)\bI(?:'ll| will) (?:finish|do it|set it|save it|sort it)|\bonce (?:they're|it's) on\b|\bwhenever\b""")
        assertFalse(line, openEndedPromise.containsMatchIn(line.replace(window, "")))
        assertTrue(line, line.endsWith("; after that, just ask me again."))
        assertFalse(line, Regex("(?i)\\bcome back\\b").containsMatchIn(line))
    }

    /**
     * The two lines Actions mapped in #227: back from Settings with Reminders still off, and no Settings screen opened
     * on the notifications route. Nothing was set and nothing retries, so neither may claim a
     * completion (against an empty result message: any claim fails) or promise to finish later.
     */
    @Test fun `the still-off and couldn't-open-notifications lines claim nothing and promise no retry`() {
        val noRetry = Regex("""(?i)\bI(?:'ll| will)\b|\bonce (?:they're|it's) on\b|\bwhenever\b|\bin the next\b|\bwithin\b""")
        for (line in listOf(PersonaLines.REMINDERS_CHANNEL_STILL_OFF, PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS)) {
            assertFalse(line, PersonaLines.overclaims(ToolOutcome.NEEDS_PERMISSION, line, ""))
            assertFalse(line, PersonaLines.overclaims(ToolOutcome.FAILED, line, ""))
            assertFalse(line, ToolOutcome.claimsCompletion(line))
            assertTrue(line, line.contains("I haven't set it"))
            assertFalse(line, noRetry.containsMatchIn(line))
            assertFalse(line, Regex("(?i)\\bcome back\\b|\\bswitch (?:it |them )?on\\b").containsMatchIn(line))
        }
        // The still-off line is judged against the tool's own channel message too: it may not claim more than it.
        assertFalse(
            PersonaLines.overclaims(
                ToolOutcome.NEEDS_PERMISSION,
                PersonaLines.REMINDERS_CHANNEL_STILL_OFF,
                PersonaLines.REMINDERS_CHANNEL_OFF,
            ),
        )
    }

    /**
     * The generic settings_unavailable fallback (mapped in #230: exact alarms, calendar and any unlisted card value):
     * nothing was done and nothing retries, so it may not claim a completion or promise to finish later, and it names no
     * setting, so it can't send the user to the wrong switch.
     */
    @Test fun `the generic couldn't-open line claims nothing, promises no retry and names no setting`() {
        val line = PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC
        val noRetry = Regex("""(?i)\bI(?:'ll| will)\b|\bonce\b|\bwhenever\b|\bin the next\b|\bwithin\b|\bcome back\b""")
        assertFalse(line, PersonaLines.overclaims(ToolOutcome.NEEDS_PERMISSION, line, ""))
        assertFalse(line, PersonaLines.overclaims(ToolOutcome.FAILED, line, ""))
        assertFalse(line, ToolOutcome.claimsCompletion(line))
        assertFalse(line, noRetry.containsMatchIn(line))
        assertTrue(line, line.contains("I haven't done it") && line.endsWith("then ask me again."))
        assertFalse(line, Regex("(?i)\\b(?:reminders?|notifications?|alarms?|exact)\\b").containsMatchIn(line))
    }

    /**
     * The inexact-reminder caveat (restored Settings how-to after QA #262): the reminder is already set, so the line may
     * not promise an automatic retry or that flipping Alarms & reminders will make "this" reminder on time. Timing
     * caveat + Settings how-to only.
     */
    @Test fun `the inexact reminder caveat warns and teaches Settings without promising a fix`() {
        val line = PersonaLines.INEXACT_REMINDER_CAVEAT
        val noRetry = Regex("""(?i)\bI(?:'ll| will)\b|\bonce\b|\bwhenever\b|\bask me again\b|\bcome back\b""")
        assertTrue(line, line.contains("may be up to about an hour late, or later while the phone is asleep"))
        assertTrue(line, line.contains("You can turn it on for Companion in your phone's Settings anytime."))
        assertFalse(line, line.contains("on time"))
        assertFalse(line, noRetry.containsMatchIn(line))
        assertFalse(line, ToolOutcome.claimsCompletion(line))
    }
}
