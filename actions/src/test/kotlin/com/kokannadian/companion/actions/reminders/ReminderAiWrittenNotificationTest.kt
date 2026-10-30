package com.kokannadian.companion.actions.reminders

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** EU-AI-OUTPUT-MARKING-SPEC E1: the reminder notification's subText says who wrote it, only for model-written ones. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class ReminderAiWrittenNotificationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val mine = Reminder(id = "r1", text = "water plants", triggerAtMillis = 1_000L, createdAtMillis = 0L)
    private val written = mine.copy(id = "r2", text = "call mom", aiWritten = true)
    private val defaultName = AndroidReminderNotifier.companionName

    @After fun restore() {
        AndroidReminderNotifier.companionName = defaultName
    }

    private fun subText(r: Reminder) =
        AndroidReminderNotifier
            .buildNotification(context, r)
            .extras
            .getCharSequence(Notification.EXTRA_SUB_TEXT)
            ?.toString()

    @Test fun subTextOnlyWhenTheModelWroteIt() {
        AndroidReminderNotifier.companionName = { "Maya" }
        assertEquals("Written by Maya", subText(written))
        assertNull(subText(mine))
        assertNull(subText(written.copy(aiWritten = false)))
    }

    @Test fun itNamesTheActiveCompanionNotAHardCodedOne() {
        AndroidReminderNotifier.companionName = { "Juno" }
        assertEquals("Written by Juno", subText(written))
        assertEquals("Written by Kai", context.getString(R.string.actions_ai_written_label, "Kai"))
        assertEquals("Created by your AI companion", context.getString(R.string.actions_ai_written_a11y))
    }

    @Test fun theSnoozeButtonCarriesTheFlagSoASnoozedCopyKeepsIt() {
        val n = AndroidReminderNotifier.buildNotification(context, written)
        val snooze = n.actions.first { it.title.toString() == context.getString(R.string.actions_reminder_snooze) }
        val intent =
            org.robolectric.Shadows
                .shadowOf(snooze.actionIntent)
                .savedIntent
        assertEquals(true, intent.getBooleanExtra(AndroidReminderNotifier.EXTRA_AI_WRITTEN, false))
    }
}
