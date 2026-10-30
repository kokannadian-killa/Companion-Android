package com.kokannadian.companion.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerTextTest {
    @Test fun adjectiveIsHyphenatedAndSingularForAnyN() {
        assertEquals("1-minute", TimerText.adjective(60))
        assertEquals("10-minute", TimerText.adjective(600))
        assertEquals("90-second", TimerText.adjective(90))
        assertEquals("1-second", TimerText.adjective(1))
        assertEquals("2-hour", TimerText.adjective(7200))
        assertEquals("1-hour", TimerText.adjective(3600))
        assertEquals("90-minute", TimerText.adjective(5400))
        assertEquals("24-hour", TimerText.adjective(86_400))
        assertEquals("3599-second", TimerText.adjective(3599))
        assertNull(TimerText.adjective(3661))
        assertNull(TimerText.adjective(0))
    }

    @Test fun aTimerPicksTheArticleAndNeverSaysMinutesTimer() {
        assertEquals("a 10-minute timer", TimerText.aTimer(600))
        assertEquals("a 1-minute timer", TimerText.aTimer(60))
        assertEquals("a 90-second timer", TimerText.aTimer(90))
        assertEquals("a 2-hour timer", TimerText.aTimer(7200))
        assertEquals("an 8-minute timer", TimerText.aTimer(480))
        assertEquals("an 11-minute timer", TimerText.aTimer(660))
        assertEquals("an 18-second timer", TimerText.aTimer(18))
        assertEquals("an 80-second timer", TimerText.aTimer(80))
        assertEquals("a 110-second timer", TimerText.aTimer(110))
        assertEquals("a timer for 1 hour 1 minute 1 second", TimerText.aTimer(3661))
        for (s in listOf(1L, 59, 60, 61, 90, 600, 3600, 5400, 7200, 86_400)) {
            val t = TimerText.aTimer(s)
            assert(!Regex("\\d+ (seconds?|minutes?|hours?) timer").containsMatchIn(t)) { t }
        }
    }

    @Test fun lengthIsANounPhrase() {
        assertEquals("10 minutes", TimerText.length(600))
        assertEquals("1 minute 30 seconds", TimerText.length(90))
        assertEquals("1 hour", TimerText.length(3600))
        assertEquals("1 hour 1 minute 1 second", TimerText.length(3661))
        assertEquals("0 seconds", TimerText.length(0))
    }
}
