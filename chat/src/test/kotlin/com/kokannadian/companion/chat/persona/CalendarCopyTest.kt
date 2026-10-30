package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * The calendar tool only opens a pre-filled "new event" screen; nothing is saved until the user taps Save there.
 * Its three surfaces, the card summary, Maya's card prompt and the tool's result line, share one phrasing
 * ([CalendarText]): `… your calendar with "Title" filled in for <when> at <location>`, each part optional.
 * The real tool's summary and result are checked against the same strings in :actions CalendarCopyToolTest.
 */
class CalendarCopyTest {
    private val today = LocalDate.of(2026, 10, 29)
    private val lines = PersonaLines({ today }, Locale.US)
    private val add = Regex("""\badd(ed)?\b""", RegexOption.IGNORE_CASE)
    private val tomorrow3pm = CalendarText.describeWhen(LocalDateTime.of(2026, 10, 30, 15, 0), today)

    private fun prompt(args: String) = lines.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, args)

    @Test fun expiryLineUsesTheOpenFilledInSummary() {
        val line = lines.approvalExpired("open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow")
        assertEquals(
            "I didn't hear back in time, so I didn't open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow. " +
                "Want me to ask again? Just say yes.",
            line,
        )
        assertFalse(line, add.containsMatchIn(line))
    }

    @Test fun failureLineDoesNotSayAdd() {
        (0..1).forEach { v ->
            val line = lines.failure(ToolNames.ADD_CALENDAR_EVENT, null, v)
            assertFalse(line, add.containsMatchIn(line))
            assertTrue(line, "open your calendar with that event filled in" in line)
        }
    }

    @Test fun allThreeSurfacesWithTitleTimeAndLocation() {
        assertEquals("3:00 PM tomorrow", tomorrow3pm)
        assertEquals(
            "open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic",
            CalendarText.summary("Dentist", tomorrow3pm, "Riverside Clinic"),
        )
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","start":"2026-10-30T15:00","end":"2026-10-30T16:00","location":"Riverside Clinic"}"""),
        )
        assertEquals(
            "Opened your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic. Tap Save to keep it.",
            CalendarText.result("Dentist", tomorrow3pm, "Riverside Clinic"),
        )
    }

    @Test fun allThreeSurfacesWithTitleAndTimeOnly() {
        assertEquals(
            "open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow",
            CalendarText.summary("Dentist", tomorrow3pm, null),
        )
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","start":"2026-10-30T15:00"}"""),
        )
        assertEquals(
            "Opened your calendar with \"Dentist\" filled in for 3:00 PM tomorrow. Tap Save to keep it.",
            CalendarText.result("Dentist", tomorrow3pm, null),
        )
    }

    @Test fun missingPartsAreLeftOutCleanly() {
        // No time yet (Maya may ask before the start is known): the location still reads naturally.
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in at Riverside Clinic? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","location":"Riverside Clinic"}"""),
        )
        assertEquals("Want me to open your calendar with a new event filled in? Tap Allow, then tap Save there to keep it.", prompt("{}"))
        assertEquals(
            "Want me to open your calendar with a new event filled in for 3:00 PM tomorrow? Tap Allow, then tap Save there to keep it.",
            prompt("""{"start":"2026-10-30T15:00","title":"  "}"""),
        )
        // An unreadable start is dropped rather than echoed back raw.
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","start":"soon"}"""),
        )
        assertEquals("open your calendar with a new event filled in", CalendarText.summary(null, null, null))
        assertEquals("Opened your calendar with a new event filled in. Tap Save to keep it.", CalendarText.result(null, null, ""))
    }

    @Test fun whenTextMatchesTheOtherDayFormats() {
        assertEquals("9:00 AM today", CalendarText.describeWhen(LocalDateTime.of(2026, 10, 29, 9, 0), today))
        assertEquals("3:00 PM on Mon, Nov 2", CalendarText.describeWhen(LocalDateTime.of(2026, 11, 2, 15, 0), today))
        assertEquals("3:00 PM on Tue, Jan 5, 2027", CalendarText.describeWhen(LocalDateTime.of(2027, 1, 5, 15, 0), today))
    }

    @Test fun promptIsTheSummaryAsAQuestion() {
        val cases =
            listOf(
                Triple("Dentist", "2026-10-30T15:00", "Riverside Clinic"),
                Triple("Lunch with Ana", "2026-11-02T12:30", null),
                Triple("Team sync", "2027-01-05T09:00", "Room 4B"),
            )
        for ((title, start, location) in cases) {
            val json =
                """{"title":"$title","start":"$start"""" + (location?.let { ""","location":"$it"""" } ?: "") + "}"
            val whenText = CalendarText.describeWhen(LocalDateTime.parse(start), today)
            val summary = CalendarText.summary(title, whenText, location)
            assertEquals("Want me to $summary? Tap Allow, then tap Save there to keep it.", prompt(json))
            assertEquals(
                "Opened " + summary.removePrefix("open ") + ". Tap Save to keep it.",
                CalendarText.result(title, whenText, location),
            )
            listOf(summary, prompt(json), CalendarText.result(title, whenText, location)).forEach {
                assertFalse(it, add.containsMatchIn(it))
                assertTrue(it, "filled in" in it)
            }
        }
    }

    @Test fun longTitlesAndLocationsAreSingleLineAndCapped() {
        val long = "Quarterly planning\n  with the whole team and also the people from the other office downtown"
        val s = CalendarText.summary(long, tomorrow3pm, long)
        assertFalse(s, '\n' in s)
        assertTrue(s, s.startsWith("open your calendar with \"Quarterly planning with the whole team and also the people…\" filled in"))
        assertTrue(s, s.endsWith(" at Quarterly planning with the whole team and also the people…"))
    }
}
