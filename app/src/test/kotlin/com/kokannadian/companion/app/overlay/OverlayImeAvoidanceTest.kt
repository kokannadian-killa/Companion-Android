package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.avatar.OverlaySprites
import org.junit.Assert.assertEquals
import org.junit.Test

/** K8: where Maya goes while the keyboard shows, and that she comes back exactly when it closes. */
class OverlayImeAvoidanceTest {
    // testBounds: 1080 x 2400 screen, 63 px navigation bar (floor 2337), 192 x 256 window (scale 1), status bar 80.
    private val nav = 2400 - 2337
    private val up = ImeState(visible = true, bottomPx = 900)

    private fun bounds(ime: ImeState) =
        testBounds.copy(
            floorY = OverlayImeAvoidance.floorY(2400, nav, ime, testBounds.topY, testBounds.winH),
            restFloorY = 2337,
        )

    @Test fun theFloorRisesToTheKeyboardTopAndComesBack() {
        assertEquals(2337, OverlayImeAvoidance.floorY(2400, nav, ImeState.HIDDEN, 80, 256))
        assertEquals(1500, OverlayImeAvoidance.floorY(2400, nav, up, 80, 256))

        fun floor(ime: ImeState) = OverlayImeAvoidance.floorY(2400, nav, ime, 80, 256)
        assertEquals("a keyboard lower than the nav bar changes nothing", 2337, floor(ImeState(true, 40)))
        assertEquals("not visible: ignored", 2337, floor(ImeState(false, 900)))
        assertEquals("never off the top (landscape keyboard)", 80 + 256, floor(ImeState(true, 2300)))
    }

    @Test fun onTheBottomEdgeSheStandsOnTheKeyboardThenBackOnTheFloor() {
        assertEquals(1500f, OverlayImeAvoidance.targetFeetY(OverlayEdge.BOTTOM, 0f, bounds(up)))
        assertEquals(2337f, OverlayImeAvoidance.targetFeetY(OverlayEdge.BOTTOM, 0f, bounds(ImeState.HIDDEN)))
    }

    @Test fun onASideEdgeOnlyALowSpotIsLiftedAndItIsRestoredExactly() {
        assertEquals("above the keyboard already: stays", 1000f, OverlayImeAvoidance.targetFeetY(OverlayEdge.LEFT, 1000f, bounds(up)))
        assertEquals("covered: lifted to the keyboard top", 1500f, OverlayImeAvoidance.targetFeetY(OverlayEdge.RIGHT, 2000f, bounds(up)))
        val closed = OverlayImeAvoidance.targetFeetY(OverlayEdge.RIGHT, 2000f, bounds(ImeState.HIDDEN))
        assertEquals("keyboard closed: back to the saved spot", 2000f, closed)
        val huge = bounds(ImeState(true, 2300))
        assertEquals(336f, OverlayImeAvoidance.targetFeetY(OverlayEdge.LEFT, 2000f, huge))
    }

    @Test fun aDropWhileTheKeyboardIsUpIsSavedWhereSheWasDropped() {
        val b = bounds(up)
        assertEquals(1200f, OverlayImeAvoidance.savedFeetYForDrop(1200f, b))
        assertEquals("dropped onto the keyboard: saved on its top", 1500f, OverlayImeAvoidance.savedFeetYForDrop(2200f, b))
        assertEquals("under the status bar", OverlayImeAvoidance.minFeetY(b), OverlayImeAvoidance.savedFeetYForDrop(0f, b))
        // ... and closing the keyboard keeps it there (nothing fights the drag).
        assertEquals(1200f, OverlayImeAvoidance.targetFeetY(OverlayEdge.LEFT, 1200f, bounds(ImeState.HIDDEN)))
    }

    @Test fun aSavedSpotIsKeptAcrossKeyboardChangesButClampedToTheScreen() {
        assertEquals("the keyboard never clamps what is saved", 2000f, OverlayImeAvoidance.keepSaved(2000f, bounds(up)))
        val landscape = testBounds.copy(screenH = 1080, floorY = 1017, restFloorY = 1017)
        assertEquals(1017f, OverlayImeAvoidance.keepSaved(2000f, landscape))
    }

    @Test fun targetGivesTheWindowPositionForEveryCase() {
        fun t(
            ime: ImeState,
            edge: OverlayEdge,
            x: Float = 500f,
            feet: Float = 2000f,
        ) = OverlayImeAvoidance.target(1080, 2400, nav, 80, ime, 192, 256, edge, x, feet, OverlaySprites.FEET_Y)
        assertEquals(OverlayPoint(500, 2337 - 250), t(ImeState.HIDDEN, OverlayEdge.BOTTOM))
        assertEquals(OverlayPoint(500, 1500 - 250), t(up, OverlayEdge.BOTTOM))
        assertEquals("x is clamped on screen", OverlayPoint(1080 - 192, 1500 - 250), t(up, OverlayEdge.BOTTOM, x = 5000f))
        assertEquals(OverlayPoint(0, 1500 - 250), t(up, OverlayEdge.LEFT))
        assertEquals(OverlayPoint(0, 2000 - 250), t(ImeState.HIDDEN, OverlayEdge.LEFT))
        assertEquals(OverlayPoint(1080 - 192, 1000 - 250), t(up, OverlayEdge.RIGHT, feet = 1000f))
    }

    @Test fun theProbeReadsInsetsFirstThenItsVisibleFrame() {
        fun read(
            visible: Boolean?,
            bottom: Int,
            frame: Int?,
        ) = OverlayImeSignal.fromProbe(visible, bottom, frame, screenH = 2400, navBottom = nav, minImePx = 80)
        assertEquals(ImeState(true, 900), read(true, 900, null))
        assertEquals("API < 30: from the frame", ImeState(true, 900), read(null, 0, 1500))
        assertEquals("tiny insets: the frame decides", ImeState(true, 700), read(true, 10, 1700))
        assertEquals(ImeState.HIDDEN, read(null, 0, 2337))
        assertEquals("a cut smaller than nav bar + 80 px is a bar, not a keyboard", ImeState.HIDDEN, read(null, 0, 2300))
        assertEquals(ImeState.HIDDEN, read(false, 0, 2337))
        assertEquals("nothing known: stay put", ImeState.HIDDEN, read(null, 0, null))
    }

    @Test fun readersCombineToTheTallestVisibleKeyboard() {
        assertEquals(ImeState(true, 900), OverlayImeSignal.combine(ImeState.HIDDEN, up))
        assertEquals(ImeState(true, 900), OverlayImeSignal.combine(ImeState(true, 800), up))
        assertEquals(ImeState.HIDDEN, OverlayImeSignal.combine(ImeState.HIDDEN, ImeState(true, 0)))
        assertEquals(ImeState.HIDDEN, OverlayImeSignal.combine())
    }
}
