package com.kokannadian.companion.core.avatar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarMoodsTest {
    @Test fun recentInputDuringDayIsIdle() = assertEquals(AvatarState.IDLE, restingState(5_000, 14))

    @Test fun justUnderTwoMinutesIsIdle() = assertEquals(AvatarState.IDLE, restingState(SLEEPY_AFTER_MS - 1, 14))

    @Test fun twoMinutesWithoutInputIsSleepy() = assertEquals(AvatarState.SLEEPY, restingState(SLEEPY_AFTER_MS, 14))

    @Test fun nightIsSleepyEvenWithRecentInput() = assertEquals(AvatarState.SLEEPY, restingState(0, 23))

    @Test fun nightBoundaries() {
        assertTrue(isNightHour(23))
        assertTrue(isNightHour(0))
        assertTrue(isNightHour(5))
        assertFalse(isNightHour(6))
        assertFalse(isNightHour(22))
    }
}
