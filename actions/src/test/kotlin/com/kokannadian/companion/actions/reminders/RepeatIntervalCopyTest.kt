package com.kokannadian.companion.actions.reminders

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/** The interval control's copy in English and French (values-fr, pending native review), incl. the plurals. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepeatIntervalCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale) =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val fr = res(Locale.CANADA_FRENCH)

    @Test fun unitsPerFrequency() {
        assertEquals(RepeatIntervalCopy.Unit.DAYS, RepeatIntervalCopy.unitFor(Freq.DAILY))
        assertEquals(RepeatIntervalCopy.Unit.WEEKS, RepeatIntervalCopy.unitFor(Freq.WEEKLY))
        assertEquals(RepeatIntervalCopy.Unit.MONTHS, RepeatIntervalCopy.unitFor(Freq.MONTHLY))
        assertNull(RepeatIntervalCopy.unitFor(Freq.WEEKDAYS))
    }

    @Test fun english() {
        val w = RepeatIntervalCopy.Unit.WEEKS
        assertEquals("Every", RepeatIntervalCopy.label(en, w))
        assertEquals("Every", RepeatIntervalCopy.label(en, w, 1))
        assertEquals("Every", RepeatIntervalCopy.label(en, w, 2))
        assertEquals("week", RepeatIntervalCopy.unitWord(en, w, 1))
        assertEquals("weeks", RepeatIntervalCopy.unitWord(en, w, 2))
        assertEquals("Repeat every week", RepeatIntervalCopy.state(en, w, 1))
        assertEquals("Repeat every 2 weeks", RepeatIntervalCopy.state(en, w, 2))
        assertEquals("Repeat every 3 days", RepeatIntervalCopy.state(en, RepeatIntervalCopy.Unit.DAYS, 3))
        assertEquals("Repeat every 12 months", RepeatIntervalCopy.state(en, RepeatIntervalCopy.Unit.MONTHS, 12))
        assertEquals("Fewer weeks between reminders", RepeatIntervalCopy.fewer(en, w))
        assertEquals("More weeks between reminders", RepeatIntervalCopy.more(en, w))
        assertEquals("Use a whole number from 1 to 52.", RepeatIntervalCopy.outOfRange(en, 52))
    }

    @Test fun french() {
        val w = RepeatIntervalCopy.Unit.WEEKS
        val d = RepeatIntervalCopy.Unit.DAYS
        val m = RepeatIntervalCopy.Unit.MONTHS
        assertEquals("Toutes les", RepeatIntervalCopy.label(fr, w))
        assertEquals("Tous les", RepeatIntervalCopy.label(fr, d))
        assertEquals("Tous les", RepeatIntervalCopy.label(fr, d, 2))
        assertEquals("Toutes les", RepeatIntervalCopy.label(fr, w, 3))
        // Interval 1: "Intervalle [1] jour", never "Tous les 1 jour".
        assertEquals("Intervalle", RepeatIntervalCopy.label(fr, d, 1))
        assertEquals("Intervalle", RepeatIntervalCopy.label(fr, w, 1))
        assertEquals("semaine", RepeatIntervalCopy.unitWord(fr, w, 1))
        assertEquals("semaines", RepeatIntervalCopy.unitWord(fr, w, 2))
        assertEquals("mois", RepeatIntervalCopy.unitWord(fr, m, 3))
        assertEquals("Répéter chaque semaine", RepeatIntervalCopy.state(fr, w, 1))
        assertEquals("Répéter toutes les 2 semaines", RepeatIntervalCopy.state(fr, w, 2))
        assertEquals("Répéter tous les 3 jours", RepeatIntervalCopy.state(fr, d, 3))
        assertEquals("Répéter tous les 12 mois", RepeatIntervalCopy.state(fr, m, 12))
        assertEquals("Moins de semaines entre les rappels", RepeatIntervalCopy.fewer(fr, w))
        assertEquals("Plus de jours entre les rappels", RepeatIntervalCopy.more(fr, d))
        assertEquals("Utilise un nombre entier de 1 à 365.", RepeatIntervalCopy.outOfRange(fr, 365))
    }
}
