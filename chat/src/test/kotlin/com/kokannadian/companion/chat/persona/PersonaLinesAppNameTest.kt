package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.text.InexactReminderCopy
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The three Settings lines that named the product now read [PersonaLines.APP_NAME], which must
 * match `R.string.app_name`. Rendered English stays the same as today's copy.
 */
class PersonaLinesAppNameTest {
    @Test
    fun `APP_NAME matches strings xml app_name`() {
        assertEquals("Companion", PersonaLines.APP_NAME)
        assertEquals(PersonaLines.APP_NAME, appNameFromStringsXml())
    }

    @Test
    fun `settings lines still render today's English`() {
        assertEquals(
            "I couldn't open Settings on this phone, so I haven't set it. " +
                "You can turn on Reminders for Companion in your phone's Settings, then ask me again.",
            PersonaLines.SETTINGS_COULDNT_OPEN,
        )
        assertEquals(
            "I couldn't open Settings on this phone, so I haven't set it. " +
                "You can turn on notifications for Companion in your phone's Settings, then ask me again.",
            PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS,
        )
        assertEquals(
            "Heads up: without the Alarms & reminders permission it " + InexactReminderCopy.DELAY + ". " +
                "You can turn it on for Companion in your phone's Settings anytime.",
            PersonaLines.INEXACT_REMINDER_CAVEAT,
        )
    }

    private fun appNameFromStringsXml(): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            val file = File(dir, "app/src/main/res/values/strings.xml")
            if (file.isFile) {
                val match =
                    Regex("""<string name="app_name">([^<]+)</string>""").find(file.readText())
                        ?: error("app_name not found in ${file.path}")
                return match.groupValues[1]
            }
            dir = dir.parentFile
        }
        error("could not find app/src/main/res/values/strings.xml from user.dir")
    }
}
