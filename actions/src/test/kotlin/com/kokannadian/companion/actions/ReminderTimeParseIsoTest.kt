package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.core.time.IsoTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

/** The tools and Maya's lines share one parser: ReminderTime.parseIso is IsoTime.parse (F3). */
class ReminderTimeParseIsoTest {
    @Test fun `parseIso and IsoTime agree on every form`() {
        val zone = ZoneId.of("America/Edmonton")
        listOf(
            "2026-10-30T15:00",
            "2026-10-30 15:00",
            "2026-10-30T15:00:00-06:00",
            "2026-10-30T21:00:00Z",
            "2026-10-30T15:00-06:00[America/Edmonton]",
            "nonsense",
        ).forEach { assertEquals(it, IsoTime.parse(it, zone), ReminderTime.parseIso(it, zone)) }
    }
}
