package com.kokannadian.companion.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayGeometryTest {
    private val b = testBounds

    @Test fun bottomIsTheDefault() {
        assertEquals(OverlayEdge.BOTTOM, OverlayGeometry.nearestEdge(540f, 1200f, b))
        assertEquals(OverlayEdge.BOTTOM, OverlayGeometry.nearestEdge(540f, 300f, b)) // high up, centre: still bottom
    }

    @Test fun sidesWinOnlyInsideTheirZoneAndWhenCloserThanTheFloor() {
        assertEquals(OverlayEdge.LEFT, OverlayGeometry.nearestEdge(60f, 1000f, b))
        assertEquals(OverlayEdge.RIGHT, OverlayGeometry.nearestEdge(1040f, 1000f, b))
        // In the left zone but right above the floor: bottom.
        assertEquals(OverlayEdge.BOTTOM, OverlayGeometry.nearestEdge(60f, 2300f, b))
        // Just outside the zone.
        assertEquals(OverlayEdge.BOTTOM, OverlayGeometry.nearestEdge(1080 * 0.2f, 1000f, b))
    }

    @Test fun windowYPutsTheAnchorOnTheFloor() {
        assertEquals(2337 - 250, OverlayGeometry.windowYOnFloor(2337f, 250, 1f))
        assertEquals(2259, OverlayGeometry.windowYOnFloor(2337f, 155, 0.5f)) // 2337 - 77.5, truncated
    }

    @Test fun heldGrabPointScales() {
        assertEquals(OverlayPoint(500 - 48, 900 - 24), OverlayGeometry.heldWindowPos(500f, 900f, 0.5f))
    }

    @Test fun dismissTargetHitTest() {
        assertTrue(OverlayGeometry.overDismissTarget(540f, 2200f, 540f, 2220f, 56f))
        assertFalse(OverlayGeometry.overDismissTarget(540f, 2100f, 540f, 2220f, 56f))
    }

    @Test fun bubbleSitsAboveHerAndStaysOnScreen() {
        val above = OverlayGeometry.bubblePos(400, 2000, 192, 256, 300, 80, b, gap = 8)
        assertEquals(OverlayPoint(400 + 96 - 150, 2000 - 8 - 80), above)
        val leftEdge = OverlayGeometry.bubblePos(0, 2000, 192, 256, 300, 80, b, gap = 8)
        assertEquals(0, leftEdge.x)
        val rightEdge = OverlayGeometry.bubblePos(888, 2000, 192, 256, 300, 80, b, gap = 8)
        assertEquals(1080 - 300, rightEdge.x)
    }

    @Test fun bubbleGoesBelowWhenThereIsNoRoomAbove() {
        val p = OverlayGeometry.bubblePos(400, 100, 192, 256, 300, 80, b, gap = 8)
        assertEquals(100 + 256 + 8, p.y)
    }
}
