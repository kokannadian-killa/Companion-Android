package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.tools.AddCalendarEventTool
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.tools.ToolNames
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

/** The real tool's card summary and result line use the same words as Maya's prompt (chat CalendarCopyTest pins all three). */
class CalendarCopyToolTest {
    private val tool = AddCalendarEventTool(FakeLauncher(), MutableClock())
    private val lines = PersonaLines({ TEST_NOW.atZone(TEST_ZONE).toLocalDate() }, Locale.US)
    private val saved = Locale.getDefault()

    // All three surfaces format the time in the copy's locale (CalendarText.copyLocale()), whatever the phone's is; pin the
    // phone's anyway so a failure here is about the copy, not the host.
    @Before fun pinLocale() = Locale.setDefault(Locale.US)

    @After fun restore() {
        Locale.setDefault(saved)
        CalendarText.is24HourClock = { false }
    }

    private fun check(
        args: String,
        details: String,
    ) = runBlocking {
        assertEquals("open your calendar with $details", tool.approvalSummary(args))
        assertEquals(
            "Want me to open your calendar with $details? Tap Allow, then tap Save there to keep it.",
            lines.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, args),
        )
        val r = tool.invoke(args)
        assertTrue(r.message, r.ok)
        assertEquals("Opened your calendar with $details. Tap Save to keep it.", r.message)
    }

    @Test fun withLocation() =
        check(
            """{"title":"Dentist","start":"2026-10-30T15:00","end":"2026-10-30T16:00","location":"Riverside Clinic"}""",
            "\"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic",
        )

    @Test fun withoutLocation() = check("""{"title":"Dentist","start":"2026-10-30T15:00"}""", "\"Dentist\" filled in for 3:00 PM tomorrow")

    @Test fun laterDateAndBlankLocation() =
        check(
            """{"title":"Lunch with Ana","start":"2026-11-02T12:30","location":" "}""",
            "\"Lunch with Ana\" filled in for 12:30 PM on Mon, Nov 2",
        )

    /**
     * Lead decision (revised F1): the real tool's summary and result and Maya's prompt follow the language of the copy
     * (English), not the phone's locale, so en-US, fr-CA and ko-KR phones all read the same; the clock follows the phone's
     * 24-hour setting.
     */
    @Test fun anyPhoneLocaleGetsTheEnglishFormatAnd24HourFollowsTheSetting() {
        for (tag in listOf("en-US", "fr-CA", "ko-KR")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            for ((h24, time) in listOf(false to "3:00 PM", true to "15:00")) {
                CalendarText.is24HourClock = { h24 }
                check("""{"title":"dentist","start":"2026-10-30T15:00"}""", "\"dentist\" filled in for $time tomorrow")
                check("""{"title":"dentist","start":"2026-10-29T15:00"}""", "\"dentist\" filled in for $time today")
                check("""{"title":"dentist","start":"2026-11-02T15:00"}""", "\"dentist\" filled in for $time on Mon, Nov 2")
            }
        }
    }

    /** F4: args it can't read get the same card summary as Maya's prompt for them, and the tool runs nothing. */
    @Test fun missingOrBadTitleAndStartFallBackToTheSharedWording() =
        runBlocking {
            val fallback = CalendarText.summary(null, null, null)
            assertEquals("open your calendar with a new event filled in", fallback)
            val launcher = FakeLauncher()
            val t = AddCalendarEventTool(launcher, MutableClock())
            val bad = listOf("{}", """{"start":"tomorrow-ish"}""", """{"title":"","start":"nope"}""", """{"title":"  "}""", "not json")
            for (args in bad) {
                assertEquals(args, fallback, t.approvalSummary(args))
                assertEquals(
                    args,
                    "Want me to $fallback? Tap Allow, then tap Save there to keep it.",
                    lines.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, args),
                )
                val r = t.invoke(args)
                assertFalse(args, r.ok)
            }
            assertTrue(launcher.launched.isEmpty())
        }
}
