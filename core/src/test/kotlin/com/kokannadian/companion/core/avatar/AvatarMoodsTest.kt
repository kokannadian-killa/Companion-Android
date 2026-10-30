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

    // ---- overlay: SLEEPY_OVERLAY when the overlay is visible, SLEEPY otherwise ----

    @Test fun overlayHiddenIsTheDefaultSoChatStaysSleepy() = assertEquals(AvatarState.SLEEPY, restingState(SLEEPY_AFTER_MS, 14))

    @Test fun idleOverlayGetsSleepyOverlay() =
        assertEquals(
            AvatarState.SLEEPY_OVERLAY,
            restingState(SLEEPY_AFTER_MS, 14, overlayVisible = true),
        )

    @Test fun nightOverlayGetsSleepyOverlay() = assertEquals(AvatarState.SLEEPY_OVERLAY, restingState(0, 2, overlayVisible = true))

    @Test fun awakeOverlayIsIdle() = assertEquals(AvatarState.IDLE, restingState(1_000, 14, overlayVisible = true))

    // ---- approvals: ASKING while one is pending, normal mood once it's gone ----

    @Test fun pendingApprovalIsAsking() = assertEquals(AvatarState.ASKING, restingState(1_000, 14, approvalPending = true))

    @Test fun pendingApprovalWinsOverSleepy() {
        assertEquals(AvatarState.ASKING, restingState(SLEEPY_AFTER_MS * 10, 23, approvalPending = true))
        assertEquals(AvatarState.ASKING, restingState(SLEEPY_AFTER_MS, 2, overlayVisible = true, approvalPending = true))
    }

    @Test fun noPendingApprovalFallsBackToTheNormalMood() {
        assertEquals(AvatarState.IDLE, restingState(1_000, 14, approvalPending = false))
        assertEquals(AvatarState.SLEEPY, restingState(0, 23, approvalPending = false))
    }
}
