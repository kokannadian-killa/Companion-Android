package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.tools.AddCalendarEventTool
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.tools.ToolNames
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** The real tool's card summary and result line use the same words as Maya's prompt (chat CalendarCopyTest pins all three). */
class CalendarCopyToolTest {
    private val tool = AddCalendarEventTool(FakeLauncher(), MutableClock())
    private val lines = PersonaLines({ TEST_NOW.atZone(TEST_ZONE).toLocalDate() }, Locale.US)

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
}
