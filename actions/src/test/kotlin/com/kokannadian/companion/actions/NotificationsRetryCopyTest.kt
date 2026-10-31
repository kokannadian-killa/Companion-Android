package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.tools.SetReminderTool
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.tools.CallOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Persona's agreed copy for the notification retry flow (QA review of #164), pinned word for word. */
class NotificationsRetryCopyTest {
    @Test fun remindersChannelOffReadsExactly() {
        assertEquals(
            "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. " +
                "If you do it in the next couple of minutes, I'll set it then; after that, just ask me again.",
            PersonaLines.REMINDERS_CHANNEL_OFF,
        )
    }

    @Test fun settingsCouldntOpenReadsExactly() {
        assertEquals(
            "I couldn't open Settings on this phone, so I haven't set it. " +
                "You can turn on Reminders for Companion in your phone's Settings, then ask me again.",
            PersonaLines.SETTINGS_COULDNT_OPEN,
        )
        assertEquals("settings_unavailable", CompanionPermission.SETTINGS_UNAVAILABLE_ERROR)
    }

    @Test fun setReminderChannelOffSaysTheSameAsTheCard() =
        runBlocking {
            for (sdk in listOf(26, 30, 33, 35)) {
                val g = TestGraph(permissions = FakePermissions(sdkInt = sdk, enabled = true, channel = false))
                val r =
                    SetReminderTool(g.engine, g.permissions, g.prompt, Dispatchers.Unconfined, newId = { "r1" })
                        .invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
                assertEquals("API $sdk", AndroidPermissionNames.CHANNEL_NOTIFICATION_SETTINGS, r.needsPermission)
                assertEquals("API $sdk", PersonaLines.REMINDERS_CHANNEL_OFF, r.message)
            }
        }

    @Test fun thisFlowSaysTurnOnNeverSwitchOn() {
        for (line in listOf(PersonaLines.REMINDERS_CHANNEL_OFF, PersonaLines.SETTINGS_COULDNT_OPEN)) {
            assertFalse(line, Regex("(?i)switch(ed)? (\\w+ )?on\\b").containsMatchIn(line))
        }
    }
}
