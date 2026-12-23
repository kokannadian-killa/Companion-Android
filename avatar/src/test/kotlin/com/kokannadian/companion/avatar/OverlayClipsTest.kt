package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayClipsTest {
    @Test fun turnStripPlaysForwardLeftToRightAndReversedRightToLeft() {
        val r = OverlaySprites.TURN_TO_RIGHT
        val l = OverlaySprites.TURN_TO_LEFT
        assertEquals(5, r.frames)
        assertEquals(10, r.fps)
        assertEquals(500L, r.durationMs)
        assertEquals((0..4).toList(), (0..4).map { r.frameAt(it * 100L) })
        assertEquals((4 downTo 0).toList(), (0..4).map { l.frameAt(it * 100L) })
        // One-shot: holds the last frame.
        assertEquals(4, r.frameAt(5_000))
        assertEquals(0, l.frameAt(5_000))
    }

    @Test fun tapIsASixFrameOneShotAt12Fps() {
        val t = OverlaySprites.TAP
        assertEquals(6, t.frames)
        assertEquals(12, t.fps)
        assertFalse(t.loop)
        assertEquals(500L, t.durationMs)
        assertEquals(5, t.frameAt(10_000))
    }

    @Test fun loopingClipsWrap() {
        val walk = OverlaySprites.forState(AvatarState.WALK_RIGHT)
        assertEquals(12, walk.fps)
        assertEquals(10, walk.frames)
        assertEquals(2, walk.frameAt(1_000)) // 12 frames into a 10-frame loop
        assertEquals(0, walk.frameAt(0))
    }

    @Test fun anchorsMatchTheArtSpec() {
        assertEquals(250, OverlaySprites.FEET_Y)
        assertEquals(96, OverlaySprites.CENTER_X)
        assertEquals(155, OverlaySprites.forState(AvatarState.SIT).anchorY)
        assertEquals(155, OverlaySprites.forState(AvatarState.SLEEPY_OVERLAY).anchorY)
        assertEquals(250, OverlaySprites.forState(AvatarState.STAND).anchorY)
        assertEquals(250, OverlaySprites.forState(AvatarState.WALK_LEFT).anchorY)
        assertEquals(96, OverlaySprites.GRAB_X)
        assertEquals(48, OverlaySprites.GRAB_Y)
        assertEquals(9, OverlaySprites.WALK_PX_PER_FRAME)
    }

    @Test fun heldIsEightFramesAt8Fps() {
        val h = OverlaySprites.forState(AvatarState.HELD)
        assertEquals(8, h.frames)
        assertEquals(8, h.fps)
        assertTrue(h.isBody)
    }

    @Test fun everyStateHasAClip() {
        AvatarState.entries.forEach { assertTrue(OverlaySprites.forState(it).frames > 0) }
    }
}
