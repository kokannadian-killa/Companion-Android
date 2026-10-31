package com.kokannadian.companion.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class IsoTimeTest {
    private val zone = ZoneId.of("America/Edmonton") // UTC-6 on Oct 30, 2026
    private val at = Instant.parse("2026-10-30T21:00:00Z")

    @Test fun `local, seconds, space, offset, Z and zoned forms all parse to the same instant`() {
        for (t in listOf(
            "2026-10-30T15:00",
            "2026-10-30T15:00:00",
            "2026-10-30 15:00",
            " 2026-10-30 15:00:00 ",
            "2026-10-30T15:00:00-06:00",
            "2026-10-30 15:00-06:00",
            "2026-10-30T21:00:00Z",
            "2026-10-30T17:00-04:00",
            "2026-10-30T15:00-06:00[America/Edmonton]",
        )) {
            assertEquals(t, at, IsoTime.parse(t, zone))
            assertEquals(t, LocalDateTime.of(2026, 10, 30, 15, 0), IsoTime.parseLocal(t, zone))
        }
    }

    @Test fun `garbage and date-only text is null`() {
        listOf("", "tomorrow at 3", "2026-10-30", "2026-13-01T10:00", "15:00").forEach { assertNull(it, IsoTime.parse(it, zone)) }
    }
}
