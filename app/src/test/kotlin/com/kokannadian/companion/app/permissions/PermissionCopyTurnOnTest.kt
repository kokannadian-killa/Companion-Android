package com.kokannadian.companion.app.permissions

import org.junit.Assert.assertEquals
import org.junit.Test

/** The notification hints say "turn on", like Persona's chat lines (never "switch … on"). */
class PermissionCopyTurnOnTest {
    @Test fun notificationHintsReadExactly() {
        assertEquals(
            "Notifications are blocked for {app}. Tap Open settings, turn them on, then come back.",
            PermissionCopy.NOTIF_BLOCKED_HINT,
        )
        assertEquals(
            "Reminder notifications are switched off for {app}. Tap Open settings, turn on Reminders, then come back.",
            PermissionCopy.NOTIF_CHANNEL_BLOCKED_HINT,
        )
    }
}
