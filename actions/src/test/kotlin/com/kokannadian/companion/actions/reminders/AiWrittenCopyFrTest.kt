package com.kokannadian.companion.actions.reminders

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The E1 label on a French phone (values-fr from AI-BANNER-DRAFT §3.3, #195; pending native review): plain strings,
 * the companion's name as the argument, and the blank-name fallbacks.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr")
class AiWrittenCopyFrTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val res = context.resources
    private val defaultName = AndroidReminderNotifier.companionName

    @After fun restore() {
        AndroidReminderNotifier.companionName = defaultName
    }

    @Test fun labelAndScreenReaderText() {
        assertEquals("Texte de Maya (IA)", AiWrittenCopy.label(res, "Maya"))
        assertEquals("Texte de Maya, ton compagnon IA", AiWrittenCopy.a11y(res, "Maya"))
        assertEquals("the name is never translated", "Texte de Bob the Great (IA)", AiWrittenCopy.label(res, "Bob the Great"))
    }

    @Test fun subTextOnTheNotification() {
        assertEquals("Juno · compagnon IA", AiWrittenCopy.subText(res, "Juno"))
        AndroidReminderNotifier.companionName = { "Juno" }
        val r = Reminder(id = "r1", text = "appeler maman", triggerAtMillis = 1_000L, createdAtMillis = 0L, aiWritten = true)
        val n = AndroidReminderNotifier.buildNotification(context, r)
        assertEquals("Juno · compagnon IA", n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString())
    }

    @Test fun blankNameFallbacks() {
        for (blank in listOf("", "   ")) {
            assertEquals("Texte de ton compagnon IA", AiWrittenCopy.label(res, blank))
            assertEquals("Texte de ton compagnon IA", AiWrittenCopy.a11y(res, blank))
            assertEquals("Compagnon IA", AiWrittenCopy.subText(res, blank))
        }
    }
}
