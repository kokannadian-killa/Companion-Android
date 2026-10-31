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
import org.junit.Assert.assertTrue
import org.junit.Test

/** Persona's agreed copy for the notification retry flow (QA review of #164), pinned word for word. */
class NotificationsRetryCopyTest {
    @Test fun remindersChannelOffReadsExactly() {
        assertEquals(
            "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. " +
                "If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again.",
            PersonaLines.REMINDERS_CHANNEL_OFF,
        )
    }

    @Test fun notificationsOffReadsExactly() {
        assertEquals(
            "Notifications are switched off for this app, so your reminder couldn't pop up and I haven't saved it. " +
                "Tap Open settings and turn them on. If you're back within two minutes of tapping Allow, I'll finish up then; " +
                "after that, just ask me again.",
            PersonaLines.NOTIFICATIONS_OFF_PROMPT,
        )
    }

    @Test fun remindersChannelStillOffReadsExactly() {
        assertEquals(
            "Notifications are on now, but Reminders are still switched off, so I haven't set it. Tap Open settings and turn on Reminders.",
            PersonaLines.REMINDERS_CHANNEL_STILL_OFF,
        )
    }

    @Test fun settingsCouldntOpenNotificationsReadsExactly() {
        assertEquals(
            "I couldn't open Settings on this phone, so I haven't set it. " +
                "You can turn on notifications for Companion in your phone's Settings, then ask me again.",
            PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS,
        )
    }

    /** Item 6: the retry window starts when Allow is tapped, and the card only says to ask again after it. */
    @Test fun retryCardsTieTheWindowToAllow() {
        for (line in listOf(PersonaLines.NOTIFICATIONS_OFF_PROMPT, PersonaLines.REMINDERS_CHANNEL_OFF)) {
            val window = "If you're back within two minutes of tapping Allow, I'll"
            assertTrue(line, line.contains(window))
            assertTrue(line, line.endsWith("; after that, just ask me again."))
            assertTrue(line, line.indexOf("ask me again") > line.indexOf(window))
        }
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
        val lines =
            listOf(
                PersonaLines.NOTIFICATIONS_OFF_PROMPT,
                PersonaLines.REMINDERS_CHANNEL_OFF,
                PersonaLines.REMINDERS_CHANNEL_STILL_OFF,
                PersonaLines.SETTINGS_COULDNT_OPEN,
                PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS,
                PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC,
            )
        for (line in lines) {
            assertFalse(line, Regex("(?i)switch(ed)? (\\w+ )?on\\b").containsMatchIn(line))
        }
    }
}
