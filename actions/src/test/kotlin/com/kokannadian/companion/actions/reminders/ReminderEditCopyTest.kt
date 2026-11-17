package com.kokannadian.companion.actions.reminders

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/** The reminder edit dialog's copy in English and French (values-fr, pending native review). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderEditCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale) =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val fr = res(Locale.CANADA_FRENCH)
    private val frFr = res(Locale.FRANCE)

    @Test fun wiresMatchTheTool() {
        assertEquals(listOf("none", "daily", "weekdays", "weekly", "monthly"), ReminderEditCopy.freqWires)
        assertEquals(listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"), ReminderEditCopy.dayWires)
        assertNull(ReminderEditCopy.freqLabel(en, "yearly"))
        assertNull(ReminderEditCopy.dayShort(en, "mon"))
        assertNull(ReminderEditCopy.dayFull(en, "XYZ"))
    }

    @Test fun english() {
        assertEquals("Edit reminder", ReminderEditCopy.title(en))
        assertEquals("Remind me to", ReminderEditCopy.textLabel(en))
        assertEquals("Next time (YYYY-MM-DD HH:MM)", ReminderEditCopy.timeLabel(en))
        assertEquals("Repeat", ReminderEditCopy.repeatHeading(en))
        assertEquals(
            listOf("Doesn't repeat", "Every day", "Every weekday", "Every week", "Every month"),
            ReminderEditCopy.freqWires.map { ReminderEditCopy.freqLabel(en, it) },
        )
        assertEquals("On these days", ReminderEditCopy.daysHeading(en))
        assertEquals(
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            ReminderEditCopy.dayWires.map { ReminderEditCopy.dayShort(en, it) },
        )
        assertEquals(
            listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
            ReminderEditCopy.dayWires.map { ReminderEditCopy.dayFull(en, it) },
        )
        assertEquals("Leave days empty to use the weekday of the next time.", ReminderEditCopy.daysHint(en))
        assertEquals("Selected", ReminderEditCopy.selectedState(en, true))
        assertEquals("Not selected", ReminderEditCopy.selectedState(en, false))
        assertEquals("Ends on (YYYY-MM-DD, optional)", ReminderEditCopy.untilLabel(en))
        assertEquals("Number of times (optional)", ReminderEditCopy.countLabel(en))
        assertEquals("Save", ReminderEditCopy.save(en))
        assertEquals("Cancel", ReminderEditCopy.cancel(en))
    }

    @Test fun french() {
        for (r in listOf(fr, frFr)) {
            assertEquals("Modifier le rappel", ReminderEditCopy.title(r))
            assertEquals("Rappelle-moi de", ReminderEditCopy.textLabel(r))
            assertEquals("Prochaine fois (AAAA-MM-JJ HH:MM)", ReminderEditCopy.timeLabel(r))
            assertEquals("Répétition", ReminderEditCopy.repeatHeading(r))
            assertEquals(
                listOf("Ne se répète pas", "Chaque jour", "Chaque jour de semaine", "Chaque semaine", "Chaque mois"),
                ReminderEditCopy.freqWires.map { ReminderEditCopy.freqLabel(r, it) },
            )
            assertEquals("Ces jours-là", ReminderEditCopy.daysHeading(r))
            assertEquals(
                listOf("lun.", "mar.", "mer.", "jeu.", "ven.", "sam.", "dim."),
                ReminderEditCopy.dayWires.map { ReminderEditCopy.dayShort(r, it) },
            )
            assertEquals(
                listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"),
                ReminderEditCopy.dayWires.map { ReminderEditCopy.dayFull(r, it) },
            )
            assertEquals("Sélectionné", ReminderEditCopy.selectedState(r, true))
            assertEquals("Non sélectionné", ReminderEditCopy.selectedState(r, false))
            assertEquals("Se termine le (AAAA-MM-JJ, facultatif)", ReminderEditCopy.untilLabel(r))
            assertEquals("Nombre de fois (facultatif)", ReminderEditCopy.countLabel(r))
            assertEquals("Enregistrer", ReminderEditCopy.save(r))
            assertEquals("Annuler", ReminderEditCopy.cancel(r))
        }
    }

    /** Every dialog string has its own French: none falls back to the English text. */
    @Test fun everyStringTranslated() {
        fun all(r: Resources): List<String?> =
            listOf(
                ReminderEditCopy.title(r),
                ReminderEditCopy.textLabel(r),
                ReminderEditCopy.timeLabel(r),
                ReminderEditCopy.repeatHeading(r),
                ReminderEditCopy.daysHeading(r),
                ReminderEditCopy.daysHint(r),
                ReminderEditCopy.selectedState(r, true),
                ReminderEditCopy.selectedState(r, false),
                ReminderEditCopy.untilLabel(r),
                ReminderEditCopy.countLabel(r),
                ReminderEditCopy.save(r),
                ReminderEditCopy.cancel(r),
            ) + ReminderEditCopy.freqWires.map { ReminderEditCopy.freqLabel(r, it) } +
                ReminderEditCopy.dayWires.flatMap { listOf(ReminderEditCopy.dayShort(r, it), ReminderEditCopy.dayFull(r, it)) }
        for ((e, f) in all(en).zip(all(fr))) assertNotEquals("untranslated: $e", e, f)
    }
}
