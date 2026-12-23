package com.kokannadian.companion.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayRunPolicyTest {
    @Test fun visibleAt12FpsWhenNothingPausesHer() {
        val r = OverlayRunPolicy.runState(OverlayConditions())
        assertTrue(r.visible)
        assertEquals(12, r.fpsCap)
        assertTrue(r.walking)
    }

    @Test fun screenOffPauses() = assertFalse(OverlayRunPolicy.runState(OverlayConditions(screenOn = false)).visible)

    @Test fun lockScreenPausesUntilUserPresent() {
        assertFalse(OverlayRunPolicy.runState(OverlayConditions(locked = true)).visible)
        assertTrue(OverlayRunPolicy.runState(OverlayConditions(locked = false)).visible)
    }

    @Test fun chatInFrontPauses() = assertFalse(OverlayRunPolicy.runState(OverlayConditions(chatInForeground = true)).visible)

    @Test fun hiddenPauses() = assertFalse(OverlayRunPolicy.runState(OverlayConditions(hiddenByUser = true)).visible)

    @Test fun batterySaverIs6FpsAndNoWalking() {
        val r = OverlayRunPolicy.runState(OverlayConditions(powerSave = true))
        assertTrue(r.visible)
        assertEquals(6, r.fpsCap)
        assertFalse(r.walking)
    }

    @Test fun frameIntervalUsesTheLowerOfClipFpsAndCap() {
        assertEquals(83L, OverlayRunPolicy.frameIntervalMs(12, 12))
        assertEquals(125L, OverlayRunPolicy.frameIntervalMs(8, 12))
        assertEquals(166L, OverlayRunPolicy.frameIntervalMs(12, 6))
        assertEquals(250L, OverlayRunPolicy.frameIntervalMs(4, 6))
    }
}
