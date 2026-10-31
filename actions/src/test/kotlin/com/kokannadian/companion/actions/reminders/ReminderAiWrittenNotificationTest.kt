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
        assertEquals("Maya · AI companion", subText(written))
        assertNull(subText(mine))
        assertNull(subText(written.copy(aiWritten = false)))
    }

    @Test fun itNamesTheActiveCompanionNotAHardCodedOne() {
        AndroidReminderNotifier.companionName = { "Juno" }
        assertEquals("Juno · AI companion", subText(written))
    }

    @Test fun aBlankNameGivesTheNamelessSubText() {
        for (blank in listOf("", "  ")) {
            AndroidReminderNotifier.companionName = { blank }
            assertEquals("AI companion", subText(written))
        }
    }

    /** Persona's final EN copy, each with its blank-name fallback; the name is a format argument, never translated. */
    @Test fun allSixStrings() {
        val res = context.resources
        assertEquals("Written by Kai (AI)", AiWrittenCopy.label(res, "Kai"))
        assertEquals("Written by your AI companion", AiWrittenCopy.label(res, " "))
        assertEquals("Written by Kai, your AI companion", AiWrittenCopy.a11y(res, "Kai"))
        assertEquals("Written by your AI companion", AiWrittenCopy.a11y(res, ""))
        assertEquals("Kai · AI companion", AiWrittenCopy.subText(res, "Kai"))
        assertEquals("AI companion", AiWrittenCopy.subText(res, ""))
        assertEquals("a renamed companion", "Written by Bob the Great (AI)", AiWrittenCopy.label(res, "Bob the Great"))
        assertEquals("Written by %1\$s (AI)", res.getText(R.string.actions_ai_written_label).toString())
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
