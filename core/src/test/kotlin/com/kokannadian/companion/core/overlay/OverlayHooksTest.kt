package com.kokannadian.companion.core.overlay

import com.kokannadian.companion.core.avatar.AvatarState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayHooksTest {
    private class FakeHost : OverlayHost {
        val shown = mutableListOf<Pair<String, Long>>()
        var hidden = 0

        override fun showBubble(
            text: String,
            durationMs: Long,
        ) {
            shown += text to durationMs
        }

        override fun hideBubble() {
            hidden++
        }
    }

    private val host = FakeHost()

    @After fun tearDown() {
        OverlayHooks.detachHost(host)
        OverlayHooks.setMood(null)
        OverlayHooks.voice = null
    }

    @Test fun bubbleIsANoOpWhileTheOverlayIsNotVisible() {
        OverlayHooks.attachHost(host)
        OverlayHooks.reportVisible(false)
        OverlayHooks.showBubble("hi", 2_000)
        assertTrue(host.shown.isEmpty())
    }

    @Test fun bubbleIsANoOpWithNoHost() {
        OverlayHooks.reportVisible(true)
        OverlayHooks.showBubble("hi", 2_000) // nothing attached: must not throw
        OverlayHooks.reportVisible(false)
    }

    @Test fun bubbleGoesToTheHostWhileVisible() {
        OverlayHooks.attachHost(host)
        OverlayHooks.reportVisible(true)
        OverlayHooks.showBubble("On it!", 3_000)
        OverlayHooks.hideBubble()
        assertEquals(listOf("On it!" to 3_000L), host.shown)
        assertEquals(1, host.hidden)
    }

    @Test fun visibilityFlowAndGetterAgree() {
        OverlayHooks.attachHost(host)
        OverlayHooks.reportVisible(true)
        assertTrue(OverlayHooks.isOverlayVisible())
        assertTrue(OverlayHooks.overlayVisible.value)
        OverlayHooks.reportVisible(false)
        assertFalse(OverlayHooks.isOverlayVisible())
        assertFalse(OverlayHooks.overlayVisible.value)
    }

    @Test fun detachReportsNotVisibleAndStopsRouting() {
        OverlayHooks.attachHost(host)
        OverlayHooks.reportVisible(true)
        OverlayHooks.detachHost(host)
        assertFalse(OverlayHooks.isOverlayVisible())
        OverlayHooks.reportVisible(true)
        OverlayHooks.showBubble("gone", 1_000)
        assertTrue(host.shown.isEmpty())
        OverlayHooks.reportVisible(false)
    }

    @Test fun detachingAnotherHostKeepsTheCurrentOne() {
        OverlayHooks.attachHost(host)
        OverlayHooks.detachHost(FakeHost())
        OverlayHooks.reportVisible(true)
        OverlayHooks.showBubble("still here", 1_000)
        assertEquals(1, host.shown.size)
    }

    @Test fun setMoodOverridesAndNullHandsBack() {
        assertNull(OverlayHooks.mood.value)
        OverlayHooks.setMood(AvatarState.LISTENING)
        assertEquals(AvatarState.LISTENING, OverlayHooks.mood.value)
        OverlayHooks.setMood(null)
        assertNull(OverlayHooks.mood.value)
    }
}
