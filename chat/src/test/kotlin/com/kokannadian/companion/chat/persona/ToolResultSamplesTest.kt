package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** [ToolResultSamples] must keep matching what the real :actions tools say, or the honesty tests prove nothing. */
class ToolResultSamplesTest {
    private val tools = File("../actions/src/main/kotlin/com/kokannadian/companion/actions/tools")

    private fun src(name: String) = File(tools, name).readText()

    @Test fun `sample messages match the real tool templates`() {
        val calendar = src("AddCalendarEventTool.kt")
        // The calendar result line lives in core's CalendarText (shared with the card summary and Maya's prompt).
        assertTrue(calendar.contains("CalendarText.result(a.title, whenText(a), a.location)"))
        assertEquals(
            CalendarText.result("Dentist", "3:00 PM tomorrow", null),
            ToolResultSamples.ok(ToolNames.ADD_CALENDAR_EVENT).message,
        )
        assertTrue(src("ClockTools.kt").contains("\"Alarm set for \$time\""))
        assertTrue(src("ClockTools.kt").contains("\"Started \${TimerText.aTimer(a.seconds.toLong())}\""))
        assertTrue(src("CreateNoteTool.kt").contains("\"Saved your note\""))
        assertTrue(src("OpenAppTool.kt").contains("\"Opening \$label.\""))
        assertTrue(src("GetAppTool.kt").contains("\"Opened the Play Store page for \${a.appName}.\""))
        val reminder = src("SetReminderTool.kt")
        assertTrue(reminder.contains("append(\"Reminder set: \\\"\")"))
        assertTrue(reminder.contains(".put(\"exact\", exact)"))
        // Delay sentence lives in core InexactReminderCopy.DELAY (shared with PermissionCopy / PersonaLines).
        assertTrue(reminder.contains("InexactReminderCopy.DELAY"))
        assertTrue(
            File("../core/src/main/kotlin/com/kokannadian/companion/core/text/InexactReminderCopy.kt")
                .readText()
                .contains("may be up to about an hour late, or later while the phone is asleep"),
        )
    }

    @Test fun `calendar tool really only opens the insert screen`() {
        val calendar = src("AddCalendarEventTool.kt")
        assertTrue(calendar.contains("ACTION_INSERT") || calendar.contains("Intent.ACTION_INSERT"))
        assertTrue(CalendarText.result("Dentist", "3:00 PM tomorrow", null).endsWith("Tap Save to keep it."))
    }
}
