package com.kokannadian.companion.core.intent

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * Weekday names are read from a table ([FallbackIntentParser.dayOf]), not DayOfWeek.valueOf: a Turkish phone, or a
 * dotted capital I typed into the text ("FR\u0130DAY", which the Unicode-aware IGNORE_CASE regex matches), never throws.
 * Eval clock: Monday 2026-11-16 12:00 America/Regina.
 */
class FallbackWeekdayLocaleTest {
    private val zone = ZoneId.of("America/Regina")
    private val clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 12, 0).atZone(zone).toInstant(), zone)
    private val parser = FallbackIntentParser(clock, zone)
    private var previous: Locale = Locale.getDefault()

    @Before fun turkish() {
        previous = Locale.getDefault()
        Locale.setDefault(Locale("tr", "TR"))
    }

    @After fun restore() = Locale.setDefault(previous)

    @Test fun `day names map the same under a Turkish default locale`() {
        assertEquals(DayOfWeek.FRIDAY, FallbackIntentParser.dayOf("Friday"))
        assertEquals(DayOfWeek.FRIDAY, FallbackIntentParser.dayOf("FRIDAY"))
        assertEquals(DayOfWeek.WEDNESDAY, FallbackIntentParser.dayOf("wednesdays"))
        assertEquals(DayOfWeek.THURSDAY, FallbackIntentParser.dayOf("THURSDAYS"))
        assertEquals("dotless i upper-cases to I, as before", DayOfWeek.FRIDAY, FallbackIntentParser.dayOf("fr\u0131day"))
        DayOfWeek.entries.forEach { assertEquals(it, FallbackIntentParser.dayOf(it.name)) }
    }

    @Test fun `unknown day text is no day, not a throw`() {
        assertNull(FallbackIntentParser.dayOf("FR\u0130DAY"))
        assertNull(FallbackIntentParser.dayOf("funday"))
        assertNull(FallbackIntentParser.dayOf(""))
    }

    @Test fun `parsing with a Turkish locale gives the same reminder dates`() {
        assertEquals(
            """{"text":"the dentist","at":"2026-11-20T14:00"}""",
            parser.parse("this FRIDAY at 2, just a heads up about the dentist")?.argsJson,
        )
        val weekly = parser.parse("every TUESDAY and thursday at 5pm remind me to stretch")
        assertEquals(ToolNames.SET_REMINDER, weekly?.name)
        assertEquals(
            """{"text":"stretch","at":"2026-11-17T17:00","repeat":{"freq":"weekly","days":["TUE","THU"]}}""",
            weekly?.argsJson,
        )
    }

    @Test fun `a dotted capital I in a day name parses without throwing`() {
        // Before: DayOfWeek.valueOf("FR\u0130DAY") threw IllegalArgumentException out of parse().
        parser.parse("this FR\u0130DAY at 2, just a heads up about the dentist")
        parser.parse("every TUESDAY and FR\u0130DAY at 5pm remind me to stretch")
        parser.parse("remind me every fr\u0130days at 9am to stretch")
    }
}
