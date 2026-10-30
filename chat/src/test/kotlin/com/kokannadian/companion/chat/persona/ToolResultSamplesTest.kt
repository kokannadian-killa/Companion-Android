package com.kokannadian.companion.chat.persona

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** [ToolResultSamples] must keep matching what the real :actions tools say, or the honesty tests prove nothing. */
class ToolResultSamplesTest {
    private val tools = File("../actions/src/main/kotlin/com/kokannadian/companion/actions/tools")

    private fun src(name: String) = File(tools, name).readText()

    @Test fun `sample messages match the real tool templates`() {
        val calendar = src("AddCalendarEventTool.kt")
        assertTrue(calendar.contains("\"Opened your calendar with \\\"\${a.title}\\\" at \$whenText filled in. Tap Save to keep it.\""))
        assertTrue(src("ClockTools.kt").contains("\"Alarm set for \$time\""))
        assertTrue(src("ClockTools.kt").contains("\"Started \${TimerText.aTimer(a.seconds.toLong())}\""))
        assertTrue(src("CreateNoteTool.kt").contains("\"Saved your note\""))
        assertTrue(src("OpenAppTool.kt").contains("\"Opening \$label.\""))
        assertTrue(src("GetAppTool.kt").contains("\"Opened the Play Store page for \${a.appName}.\""))
        val reminder = src("SetReminderTool.kt")
        assertTrue(reminder.contains("append(\"Reminder set: \\\"\")"))
        assertTrue(reminder.contains(".put(\"exact\", exact)"))
        assertTrue(reminder.contains("it may be up to about an hour late"))
    }

    @Test fun `calendar tool really only opens the insert screen`() {
        val calendar = src("AddCalendarEventTool.kt")
        assertTrue(calendar.contains("ACTION_INSERT") || calendar.contains("Intent.ACTION_INSERT"))
        assertTrue(calendar.contains("Tap Save to keep it."))
    }
}
