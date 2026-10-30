package com.kokannadian.companion.actions.reminders

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lock-screen privacy: the reminder text is VISIBILITY_PRIVATE; the public version only says "Reminder". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderNotificationRobolectricTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val reminder = Reminder(id = "r1", text = "take the blue pill", triggerAtMillis = 1_000L, createdAtMillis = 0L)

    @Test fun reminderIsPrivateWithAGenericPublicVersion() {
        val n = AndroidReminderNotifier.buildNotification(context, reminder)
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, n.visibility)
        assertEquals("take the blue pill", n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())

        assertNotNull(n.publicVersion)
        val pub = n.publicVersion!!
        assertEquals(NotificationCompat.VISIBILITY_PUBLIC, pub.visibility)
        assertEquals("Reminder", pub.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        val shown =
            pub.extras.keySet().joinToString(" ") {
                pub.extras
                    .get(it)
                    ?.toString()
                    .orEmpty()
            }
        assertFalse("public version must not leak the reminder text", shown.contains("blue pill"))
    }

    @Test fun usesTheRemindersChannel() =
        assertEquals(AndroidReminderNotifier.CHANNEL_ID, AndroidReminderNotifier.buildNotification(context, reminder).channelId)
}
