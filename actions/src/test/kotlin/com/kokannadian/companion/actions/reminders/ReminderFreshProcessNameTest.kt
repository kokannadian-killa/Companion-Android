package com.kokannadian.companion.actions.reminders

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A reminder that fires in a fresh process (alarm, no ChatSession, nothing installed the name): the notifier reads the
 * saved active companion itself ([CompanionNameMirror]). With nothing saved it uses the nameless fallback, never the
 * roster's default companion (EU-AI-OUTPUT-MARKING-SPEC E1; Store's review on #196).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderFreshProcessNameTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val written = Reminder(id = "r9", text = "stretch", triggerAtMillis = 1_000L, createdAtMillis = 0L, aiWritten = true)

    private fun subText() =
        AndroidReminderNotifier
            .buildNotification(context, written)
            .extras
            .getCharSequence(Notification.EXTRA_SUB_TEXT)
            ?.toString()

    @Test fun noSavedSelectionGivesTheGenericSubTextNotTheRosterDefault() {
        assertEquals("", CompanionNameMirror.read(context))
        assertEquals("AI companion", subText())
        assertNotEquals("${CompanionRoster.default.defaultName} · AI companion", subText())
    }

    @Test fun aSavedSelectionIsReadWithoutAChatSession() {
        CompanionNameMirror.write(context, "Ava Rose")
        assertEquals("Ava Rose · AI companion", subText())
        CompanionNameMirror.write(context, "Juno") // switched or renamed later
        assertEquals("Juno · AI companion", subText())
    }

    @Test fun aBlankSavedNameClearsItBackToTheFallback() {
        CompanionNameMirror.write(context, "Juno")
        CompanionNameMirror.write(context, "   ")
        assertEquals("", CompanionNameMirror.read(context))
        assertEquals("AI companion", subText())
    }

    @Test
    @Config(qualifiers = "fr")
    fun frenchFreshProcess() {
        assertEquals("Compagnon IA", subText())
        CompanionNameMirror.write(context, "Juno")
        assertEquals("Juno · compagnon IA", subText())
    }

    /**
     * Names go up to 24 characters (PersonaPrompt.MAX_NAME_LENGTH), so the subText is at most 39 characters (EN and FR;
     * the review estimated 40). We never cut it: the whole name and the "AI companion" part reach the notification, and any
     * ellipsis on a narrow header line is the system's (QA check on a small phone, spec E1).
     */
    @Test fun aLongNameIsPassedWholeAndKeepsTheAiPart() {
        val name = "Abcdefghijklmnopqrstuvwx"
        assertEquals(PersonaPrompt.MAX_NAME_LENGTH, name.length)
        CompanionNameMirror.write(context, name)
        val en = subText()!!
        assertEquals("$name · AI companion", en)
        assertEquals(name.length + " · AI companion".length, en.length)
        assertTrue(en.length <= 40)
        assertTrue(en.endsWith("AI companion"))
        val fr = AiWrittenCopy.subText(context.createConfigurationContext(frConfig()).resources, name)
        assertEquals("$name · compagnon IA", fr)
        assertTrue(fr.length <= 40)
        assertTrue(fr.endsWith("compagnon IA"))
    }

    private fun frConfig() =
        android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(java.util.Locale.FRENCH)
        }
}
