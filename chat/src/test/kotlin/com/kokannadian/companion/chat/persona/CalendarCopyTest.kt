package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/** The calendar tool only opens a pre-filled "new event" screen; nothing is saved until the user taps Save there. */
class CalendarCopyTest {
    private val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)
    private val add = Regex("""\badd(ed)?\b""", RegexOption.IGNORE_CASE)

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

    @Test fun cardPromptSaysOpenFilledIn() {
        val line = lines.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, """{"title":"Dentist","start":"2026-10-30T15:00"}""")
        assertTrue(line, line.startsWith("Want me to open your calendar with \"Dentist\" filled in, "))
        // feature/chat-native: the prompt also says the user saves it in the calendar (matches the tool's "Tap Save to keep it.").
        assertTrue(line, line.endsWith("? Tap Allow, then tap Save there to keep it."))
        assertFalse(line, add.containsMatchIn(line))
    }
}
