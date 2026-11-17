package com.kokannadian.companion.actions.reminders

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.R
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Day
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Message
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Msg
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.When
import com.kokannadian.companion.core.text.InexactReminderCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.NumberFormat
import java.time.LocalDateTime
import java.util.Locale

/** The Reminders & Notes screen's copy in English, fr-CA and fr-FR (values-fr, pending native review). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemindersScreenCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale) =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val frCa = res(Locale.CANADA_FRENCH)
    private val frFr = res(Locale.FRANCE)
    private val fr = listOf(frCa, frFr)

    private val today6pm = When(Day.TODAY, LocalDateTime.of(2026, 10, 29, 18, 0))
    private val tomorrow8am = When(Day.TOMORROW, LocalDateTime.of(2026, 10, 30, 8, 0))
    private val fri915 = When(Day.OTHER, LocalDateTime.of(2026, 10, 30, 9, 15))

    @Test fun englishScreen() {
        assertEquals("Reminders & Notes", RemindersScreenCopy.title(en))
        assertEquals("Refresh", RemindersScreenCopy.refresh(en))
        assertEquals("Refresh reminders and notes", RemindersScreenCopy.refreshA11y(en))
        assertEquals("Done", RemindersScreenCopy.done(en))
        assertEquals("Done, close Reminders & Notes", RemindersScreenCopy.doneA11y(en))
        assertEquals("Upcoming reminders", RemindersScreenCopy.remindersHeading(en))
        assertEquals("No reminders set. Ask me to remind you about something.", RemindersScreenCopy.remindersEmpty(en))
        assertEquals("Notes", RemindersScreenCopy.notesHeading(en))
        assertEquals("No notes yet. Ask me to save a note.", RemindersScreenCopy.notesEmpty(en))
        assertEquals("Quick check: delete your note \"x\"?", RemindersScreenCopy.quickCheck(en, "delete your note \"x\""))
        assertEquals(
            "That request expired after 2 minutes, so I didn't delete your note \"x\". Nothing changed.",
            RemindersScreenCopy.expired(en, "delete your note \"x\""),
        )
        assertEquals("Allow", RemindersScreenCopy.allow(en))
        assertEquals("Not now", RemindersScreenCopy.notNow(en))
        assertEquals("Dismiss", RemindersScreenCopy.dismiss(en))
        assertEquals("Exact", RemindersScreenCopy.exact(en))
        assertEquals("Inexact: " + InexactReminderCopy.DELAY, RemindersScreenCopy.inexact(en))
        assertEquals("Missed: notifications were off", RemindersScreenCopy.missed(en))
        assertEquals("Repeats every week on Mon", RemindersScreenCopy.repeats(en, "every week on Mon"))
        assertEquals("Edit", RemindersScreenCopy.edit(en))
        assertEquals("Edit reminder call mom", RemindersScreenCopy.editA11y(en, "call mom"))
        assertEquals("Skip next", RemindersScreenCopy.skipNext(en))
        assertEquals("Skip next: reminder call mom", RemindersScreenCopy.skipNextA11y(en, "call mom"))
        assertEquals("Cancel", RemindersScreenCopy.cancel(en))
        assertEquals("Cancel reminder call mom", RemindersScreenCopy.cancelA11y(en, "call mom"))
        assertEquals("Delete all", RemindersScreenCopy.deleteAll(en))
        assertEquals("Delete all of the repeating reminder call mom", RemindersScreenCopy.deleteAllA11y(en, "call mom"))
        assertEquals("Delete", RemindersScreenCopy.deleteNote(en))
        assertEquals("Delete note groceries", RemindersScreenCopy.deleteNoteA11y(en, "groceries"))
        assertEquals("Showing the 2,000 most recent notes. 10 older notes aren't shown.", RemindersScreenCopy.moreNotes(en, 10, 2_000))
        assertEquals("Showing the 2,000 most recent notes. 1 older note isn't shown.", RemindersScreenCopy.moreNotes(en, 1, 2_000))
    }

    @Test fun englishWhenAndRepeat() {
        assertEquals("Today, 6:00 PM", RemindersScreenCopy.whenLabel(en, today6pm))
        assertEquals("Tomorrow, 8:00 AM", RemindersScreenCopy.whenLabel(en, tomorrow8am))
        assertEquals("Fri, Oct 30, 9:15 AM", RemindersScreenCopy.whenLabel(en, fri915))
        assertEquals("Tomorrow, 8:00 AM, every week on Mon, Fri", RemindersScreenCopy.whenLabel(en, tomorrow8am, "every week on Mon, Fri"))
        // The tool's repeat_label passes through; older builds' bare names (or none) get this screen's phrase.
        assertEquals("every 2 weeks on Mon", RemindersScreenCopy.repeatPhrase(en, "every 2 weeks on Mon", "weekly"))
        assertEquals("every day", RemindersScreenCopy.repeatPhrase(en, "daily", "daily"))
        assertEquals("every weekday", RemindersScreenCopy.repeatPhrase(en, "", "weekdays"))
        assertEquals("every week", RemindersScreenCopy.repeatPhrase(en, "weekly", "weekly"))
        assertEquals("every month", RemindersScreenCopy.repeatPhrase(en, "", "monthly"))
        assertEquals("", RemindersScreenCopy.repeatPhrase(en, "", "none"))
        assertEquals("", RemindersScreenCopy.repeatPhrase(en, "none", "none"))
    }

    @Test fun englishMessages() {
        fun m(
            msg: Msg,
            vararg args: Any,
        ) = RemindersScreenCopy.message(en, Message.Copy(msg, args.toList()))
        assertEquals("Use a date and time like 2026-10-30 08:00.", m(Msg.BAD_TIME))
        assertEquals("Nothing to change.", m(Msg.NOTHING_TO_CHANGE))
        assertEquals("I can repeat reminders daily, on weekdays, weekly or monthly.", m(Msg.BAD_FREQ))
        assertEquals("I didn't recognise that day. Use Mon-Sun.", m(Msg.BAD_DAY))
        assertEquals("I couldn't understand the end date. Use a date like 2026-12-31.", m(Msg.BAD_UNTIL))
        assertEquals("The end date is before the first reminder.", m(Msg.UNTIL_BEFORE_FIRST))
        assertEquals("The end date can be at most 10 years away.", m(Msg.UNTIL_TOO_FAR, 10))
        assertEquals("The number of times should be a whole number from 1 to 1000.", m(Msg.BAD_COUNT, 1000))
        assertEquals("How often should it repeat? Use a whole number from 1 to 365 days.", m(Msg.BAD_INTERVAL_DAYS, 365))
        assertEquals("How often should it repeat? Use a whole number from 1 to 52 weeks.", m(Msg.BAD_INTERVAL_WEEKS, 52))
        assertEquals("How often should it repeat? Use a whole number from 1 to 12 months.", m(Msg.BAD_INTERVAL_MONTHS, 12))
        assertEquals("Okay, nothing changed.", m(Msg.NOTHING_CHANGED))
        // Plurals (lint PluralsCandidate); the real maxes are always > 1, but 1 still reads right.
        assertEquals("The end date can be at most 1 year away.", m(Msg.UNTIL_TOO_FAR, 1))
        assertEquals("How often should it repeat? Use a whole number from 1 to 1 week.", m(Msg.BAD_INTERVAL_WEEKS, 1))
        // A tool's own line is shown as the tool wrote it, in any locale.
        assertEquals("Deleted your note \"x\".", RemindersScreenCopy.message(frCa, Message.Tool("Deleted your note \"x\".")))
    }

    @Test fun frenchScreen() {
        for (r in fr) {
            assertEquals("Rappels et notes", RemindersScreenCopy.title(r))
            assertEquals("Actualiser", RemindersScreenCopy.refresh(r))
            assertEquals("Terminé", RemindersScreenCopy.done(r))
            assertEquals("Rappels à venir", RemindersScreenCopy.remindersHeading(r))
            assertEquals("Aucun rappel. Demande-moi de te rappeler quelque chose.", RemindersScreenCopy.remindersEmpty(r))
            assertEquals("Pas encore de notes. Demande-moi d'enregistrer une note.", RemindersScreenCopy.notesEmpty(r))
            // Typography rule (docs/fr/MODEL-SETUP-STRINGS.md): U+00A0 before ":", U+202F before "?".
            assertEquals("Petite vérification\u00A0: supprimer\u202F?", RemindersScreenCopy.quickCheck(r, "supprimer"))
            assertEquals("Autoriser", RemindersScreenCopy.allow(r))
            assertEquals("Pas maintenant", RemindersScreenCopy.notNow(r))
            assertEquals("Fermer", RemindersScreenCopy.dismiss(r))
            assertEquals("Précis", RemindersScreenCopy.exact(r))
            assertTrue(RemindersScreenCopy.inexact(r), RemindersScreenCopy.inexact(r).startsWith("Approximatif\u00A0: "))
            assertEquals("Manqué\u00A0: les notifications étaient désactivées", RemindersScreenCopy.missed(r))
            assertEquals("Modifier le rappel appeler maman", RemindersScreenCopy.editA11y(r, "appeler maman"))
            assertEquals("Sauter le prochain rappel appeler maman", RemindersScreenCopy.skipNextA11y(r, "appeler maman"))
            assertEquals("Annuler le rappel appeler maman", RemindersScreenCopy.cancelA11y(r, "appeler maman"))
            assertEquals("Supprimer la note courses", RemindersScreenCopy.deleteNoteA11y(r, "courses"))
            assertEquals("Aujourd'hui, 18:00", RemindersScreenCopy.whenLabel(r, today6pm))
            assertEquals("Demain, 08:00", RemindersScreenCopy.whenLabel(r, tomorrow8am))
            assertEquals("chaque jour", RemindersScreenCopy.repeatPhrase(r, "daily", "daily"))
            assertEquals("D'accord, rien n'a changé.", RemindersScreenCopy.message(r, Message.Copy(Msg.NOTHING_CHANGED)))
            assertEquals(
                "Toutes les combien de semaines\u202F? Utilise un nombre entier de 1 à 52 semaines.",
                RemindersScreenCopy.message(r, Message.Copy(Msg.BAD_INTERVAL_WEEKS, listOf(52))),
            )
        }
        // Dates follow the locale: "ven. 30 oct." and the 24-hour clock.
        val date = RemindersScreenCopy.whenLabel(frCa, fri915)
        assertTrue(date, date.startsWith("ven. 30 oct.") && date.endsWith(", 09:15"))
        // The cap is grouped the French way (no "2,000").
        for (r in fr) {
            val loc = r.configuration.locales[0]
            val more = RemindersScreenCopy.moreNotes(r, 10, 2_000)
            assertEquals(
                "Affichage des ${NumberFormat.getIntegerInstance(
                    loc,
                ).format(2_000)} notes les plus récentes. 10 notes plus anciennes ne sont pas affichées.",
                more,
            )
            assertFalse(more, more.contains("2,000"))
            assertEquals(
                "Affichage des ${NumberFormat.getIntegerInstance(
                    loc,
                ).format(2_000)} notes les plus récentes. 1 note plus ancienne n'est pas affichée.",
                RemindersScreenCopy.moreNotes(r, 1, 2_000),
            )
        }
    }

    /**
     * No English fallback: every actions_screen_* string (and the plural) has its own French in fr-CA and fr-FR. The
     * only ones allowed to read the same are "Notes" (the same word in French) and the two "%1$s, %2$s" joiners.
     */
    @Test fun everyScreenStringHasFrench() {
        val same = setOf("actions_screen_notes_heading", "actions_screen_when_date", "actions_screen_when_repeat")
        val ids =
            R.string::class.java.fields
                .filter { it.name.startsWith("actions_screen_") }
                .map { it.name to it.getInt(null) }
        assertTrue("found the strings: ${ids.size}", ids.size >= 45)
        for (r in fr) {
            for ((name, id) in ids) {
                val e = en.getString(id)
                val f = r.getString(id)
                if (name in same) assertEquals(name, e, f) else assertNotEquals("untranslated $name: $e", e, f)
            }
            for (n in listOf(1, 2, 10)) {
                assertNotEquals(
                    en.getQuantityString(R.plurals.actions_screen_more_notes, n, "2", n),
                    r.getQuantityString(R.plurals.actions_screen_more_notes, n, "2", n),
                )
            }
            assertEquals(
                "La date de fin peut être au plus dans 10 ans.",
                RemindersScreenCopy.message(r, Message.Copy(Msg.UNTIL_TOO_FAR, listOf(10))),
            )
            for (m in Msg.entries) {
                val args = listOf(7)
                assertNotEquals(
                    m.name,
                    RemindersScreenCopy.message(en, Message.Copy(m, args)),
                    RemindersScreenCopy.message(r, Message.Copy(m, args)),
                )
            }
        }
    }
}
