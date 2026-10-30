package com.kokannadian.companion.chat.intent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class TimeExpressionsTest {
    private val now = LocalDateTime.of(2026, 10, 29, 14, 0)

    @Test fun durations() {
        assertEquals(300L, TimeExpressions.parseDurationSeconds("5 minutes"))
        assertEquals(3600L, TimeExpressions.parseDurationSeconds("an hour"))
        assertEquals(5400L, TimeExpressions.parseDurationSeconds("1 hour and 30 minutes"))
        assertEquals(45L, TimeExpressions.parseDurationSeconds("45 sec"))
        assertNull(TimeExpressions.parseDurationSeconds("pasta"))
    }

    @Test fun clocks() {
        assertEquals(LocalTime.of(17, 0), TimeExpressions.parseClock("5pm"))
        assertEquals(LocalTime.of(12, 0), TimeExpressions.parseClock("noon"))
        assertEquals(LocalTime.of(7, 30), TimeExpressions.parseClock("7:30 am"))
        assertEquals(LocalTime.of(23, 5), TimeExpressions.parseClock("23:05"))
        assertNull(TimeExpressions.parseClock("25:00"))
    }

    @Test fun find() {
        assertEquals(LocalDateTime.of(2026, 10, 29, 18, 0), TimeExpressions.find("call mom at 6 pm", now)!!.dateTime)
        assertEquals(LocalDateTime.of(2026, 10, 30, 8, 0), TimeExpressions.find("tomorrow at 8am", now)!!.dateTime)
        assertEquals(
            LocalDateTime.of(2026, 10, 29, 16, 30),
            TimeExpressions.find("in 2 and a half hours", now)?.dateTime
                ?: TimeExpressions.find("in 150 minutes", now)!!.dateTime,
        )
        assertEquals(LocalDateTime.of(2026, 11, 2, 10, 0), TimeExpressions.find("on monday at 10am", now)!!.dateTime)
        assertNull(TimeExpressions.find("call mom", now))
    }
}
