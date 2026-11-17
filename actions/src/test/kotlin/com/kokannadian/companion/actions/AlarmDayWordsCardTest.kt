package com.kokannadian.companion.actions

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.reminders.ToolCopy
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.LocalDateTime
import java.util.Locale

/**
 * feature/alarm-day-words: what the fallback parser proposes for "alarm for 7 tomorrow" / "… today" and what the card
 * then says agree with when the clock app really rings (ACTION_SET_ALARM is hour + minute only, so it rings at the next
 * one). A day word the next ring can't honour gives no proposal, never a card naming the wrong day.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlarmDayWordsCardTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale): Resources =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val frCa = res(Locale.CANADA_FRENCH)

    private fun clockAt(
        h: Int,
        m: Int,
    ): Clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, h, m).atZone(TEST_ZONE).toInstant(), TEST_ZONE)

    /** The card for what the parser proposes at [h]:[m], or null when it proposes nothing. */
    private fun card(
        r: Resources,
        h: Int,
        m: Int,
        text: String,
    ): String? {
        val now = clockAt(h, m)
        val call = FallbackIntentParser(now, TEST_ZONE).parse(text) ?: return null
        assertEquals(ToolNames.SET_ALARM, call.name)
        return ToolCopy.render(r, requireNotNull(SetAlarmTool(FakeLauncher(), now).approvalDisplay(call.argsJson)))
    }

    @Test fun englishCardsNameTheDayTheWordsAsked() {
        assertEquals("set an alarm for 7:00 AM tomorrow", card(en, 12, 0, "alarm for 7 tomorrow"))
        assertEquals("set an alarm for 7:00 PM today", card(en, 12, 0, "alarm for 7 today"))
        assertEquals("set an alarm for 7:00 AM today", card(en, 6, 0, "alarm for 7 today"))
        assertEquals("set an alarm for 7:00 PM tomorrow", card(en, 20, 0, "alarm for 7pm tomorrow"))
        assertEquals("set an alarm for 6:30 PM today", card(en, 12, 0, "set an alarm at 6:30 today"))
        assertEquals("set an alarm for 12:00 PM tomorrow", card(en, 13, 0, "alarm at noon tomorrow"))
    }

    @Test fun frenchCardsNameTheDayTheWordsAsked() {
        assertEquals("régler une alarme pour demain à 07:00", card(frCa, 12, 0, "alarm for 7 tomorrow"))
        assertEquals("régler une alarme pour aujourd'hui à 19:00", card(frCa, 12, 0, "alarm for 7 today"))
        assertEquals("régler une alarme pour demain à 19:00", card(frCa, 20, 0, "alarm for 7pm tomorrow"))
    }

    @Test fun noCardWhenTheClockAppWouldRingOnAnotherDay() {
        assertNull(card(en, 6, 0, "alarm for 7 tomorrow")) // would ring at 7 today
        assertNull(card(en, 12, 0, "alarm for 7pm tomorrow")) // would ring at 7 pm today
        assertNull(card(en, 20, 0, "alarm for 7 today")) // 7 am and 7 pm have both passed
        assertNull(card(en, 19, 0, "alarm at 7 today")) // this minute has started: tomorrow
    }

    @Test fun everyProposedCardMatchesItsDayWordAllDay() {
        for (minute in 0 until 24 * 60 step 7) {
            val h = minute / 60
            val m = minute % 60
            card(en, h, m, "alarm for 7 tomorrow")?.let { assertEquals("$h:$m $it", true, it.endsWith(" tomorrow")) }
            card(en, h, m, "alarm for 7 today")?.let { assertEquals("$h:$m $it", true, it.endsWith(" today")) }
            card(en, h, m, "alarm for 18:30 tomorrow")?.let { assertEquals("$h:$m $it", true, it.endsWith(" tomorrow")) }
        }
    }
}
