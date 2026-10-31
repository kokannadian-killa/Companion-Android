package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.avatar.OverlaySprites
import com.kokannadian.companion.core.avatar.AvatarState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayStateMachineTest {
    private val rnd = FixedRandom(0.9f)
    private val sm = OverlayStateMachine(testBounds, rnd)
    private val idle = OverlayEnv()

    /** Ticks in 50 ms steps (well under the 250 ms clamp). */
    private fun run(
        ms: Long,
        env: OverlayEnv = idle,
    ): OverlayFrame {
        var f = sm.frame()
        var left = ms
        while (left > 0) {
            val step = minOf(50L, left)
            f = sm.tick(step, env)
            left -= step
        }
        return f
    }

    private fun runUntil(
        mode: OverlayStateMachine.Mode,
        env: OverlayEnv = idle,
        maxMs: Long = 60_000,
    ) {
        var t = 0L
        while (sm.mode != mode && t < maxMs) {
            sm.tick(50, env)
            t += 50
        }
        assertEquals(mode, sm.mode)
    }

    @Test fun startsStandingOnTheBottomEdgeWithFeetOnTheFloor() {
        val f = sm.frame()
        assertEquals(OverlayStateMachine.Mode.STAND, sm.mode)
        assertEquals(OverlayEdge.BOTTOM, sm.edge)
        assertEquals(testBounds.floorY - OverlaySprites.FEET_Y, f.y)
    }

    @Test fun walksAlongTheBottomAtNinePxPerFrameAt12Fps() {
        rnd.f = 0.9f // no sit; target to the right of centre, already facing right
        runUntil(OverlayStateMachine.Mode.WALK)
        assertEquals(AvatarState.WALK_RIGHT, sm.state)
        val x0 = sm.x
        run(500)
        assertEquals(9 * 12 * 0.5f, sm.x - x0, 0.5f) // 54 px in half a second at scale 1
        assertEquals(OverlaySprites.forState(AvatarState.WALK_RIGHT), sm.frame().clip)
    }

    @Test fun turnsFirstWhenTheTargetIsBehindHer() {
        rnd.f = 0.3f // no sit (>= 0.25); target 0.3 * maxX is left of centre
        runUntil(OverlayStateMachine.Mode.TURN)
        assertSame(OverlaySprites.TURN_TO_LEFT, sm.frame().clip)
        assertTrue(sm.frame().clip.reversed)
        run(OverlaySprites.TURN_TO_LEFT.durationMs)
        assertEquals(OverlayStateMachine.Mode.WALK, sm.mode)
        assertEquals(AvatarState.WALK_LEFT, sm.state)
        assertFalse(sm.facingRight)
    }

    @Test fun turnsAroundAtTheEndOfTheScreen() {
        rnd.f = 1.0f // target = maxX: she walks into the right end
        runUntil(OverlayStateMachine.Mode.WALK)
        runUntil(OverlayStateMachine.Mode.TURN)
        assertEquals(testBounds.maxX.toFloat(), sm.x, 0.01f)
        assertSame(OverlaySprites.TURN_TO_LEFT, sm.frame().clip)
        run(OverlaySprites.TURN_TO_LEFT.durationMs)
        assertEquals(AvatarState.WALK_LEFT, sm.state)
    }

    @Test fun neverLeavesTheScreen() {
        rnd.f = 0.999f
        repeat(2_000) {
            sm.tick(50, idle)
            assertTrue(sm.x >= 0f && sm.x <= testBounds.maxX)
        }
    }

    @Test fun sitsWithTheSeatLineOnTheScreenEdge() {
        rnd.f = 0.1f // < SIT_CHANCE
        runUntil(OverlayStateMachine.Mode.SIT)
        val f = sm.frame()
        assertEquals(AvatarState.SIT, sm.state)
        assertEquals(testBounds.floorY - OverlaySprites.SEAT_Y, f.y)
        run(OverlayStateMachine.SIT_MIN_MS)
        assertEquals(OverlayStateMachine.Mode.STAND, sm.mode)
    }

    @Test fun sleepyUsesSleepyOverlayAlignedLikeSit() {
        val f = run(100, OverlayEnv(resting = AvatarState.SLEEPY_OVERLAY))
        assertEquals(AvatarState.SLEEPY_OVERLAY, sm.state)
        assertEquals(testBounds.floorY - OverlaySprites.SEAT_Y, f.y)
        run(100)
        assertEquals(OverlayStateMachine.Mode.STAND, sm.mode)
    }

    @Test fun asksWhileAnApprovalIsPendingAndStopsWalking() {
        rnd.f = 0.9f
        runUntil(OverlayStateMachine.Mode.WALK)
        val x = sm.x
        run(2_000, OverlayEnv(resting = AvatarState.ASKING))
        assertEquals(AvatarState.ASKING, sm.state)
        assertEquals(x, sm.x, 0.01f)
        run(100)
        assertNotEquals(AvatarState.ASKING, sm.state)
    }

    @Test fun moodOverrideWinsOverAskingAndNullHandsBack() {
        run(100, OverlayEnv(mood = AvatarState.LISTENING, resting = AvatarState.ASKING))
        assertEquals(AvatarState.LISTENING, sm.state)
        run(100, OverlayEnv(mood = null, resting = AvatarState.ASKING))
        assertEquals(AvatarState.ASKING, sm.state)
        run(100, OverlayEnv())
        assertEquals(OverlayStateMachine.Mode.STAND, sm.mode)
    }

    @Test fun batterySaverNeverWalks() {
        rnd.f = 0.9f
        val saver = OverlayEnv(walking = false)
        repeat(1_000) {
            sm.tick(50, saver)
            assertNotEquals(OverlayStateMachine.Mode.WALK, sm.mode)
            assertNotEquals(OverlayStateMachine.Mode.TURN, sm.mode)
        }
    }

    @Test fun batterySaverStopsAWalkInProgress() {
        rnd.f = 0.9f
        runUntil(OverlayStateMachine.Mode.WALK)
        sm.tick(50, OverlayEnv(walking = false))
        assertEquals(OverlayStateMachine.Mode.STAND, sm.mode)
    }

    @Test fun heldPinsTheGrabPointToTheFinger() {
        sm.startDrag(500f, 900f)
        sm.drag(600f, 1000f)
        val f = sm.tick(50, idle)
        assertEquals(AvatarState.HELD, sm.state)
        assertEquals(600 - OverlaySprites.GRAB_X, f.x)
        assertEquals(1000 - OverlaySprites.GRAB_Y, f.y)
        // An override doesn't take her out of the finger.
        sm.tick(50, OverlayEnv(resting = AvatarState.ASKING))
        assertEquals(AvatarState.HELD, sm.state)
    }

    @Test fun releaseSnapsToTheBottomByDefault() {
        sm.startDrag(500f, 1200f)
        assertEquals(OverlayEdge.BOTTOM, sm.endDrag(500f, 1200f))
        assertEquals(OverlayStateMachine.Mode.STAND, sm.mode)
        assertEquals(500f - OverlaySprites.GRAB_X, sm.x, 0.5f)
        assertEquals(testBounds.floorY - OverlaySprites.FEET_Y, sm.frame().y)
    }

    @Test fun releaseNearASideSnapsToThatSideAndSheDoesNotWalkThere() {
        rnd.f = 0.9f
        sm.startDrag(100f, 800f)
        assertEquals(OverlayEdge.LEFT, sm.endDrag(100f, 800f))
        assertEquals(0f, sm.x, 0.01f)
        repeat(400) {
            sm.tick(50, idle)
            assertNotEquals(OverlayStateMachine.Mode.WALK, sm.mode)
        }
        sm.startDrag(1050f, 800f)
        assertEquals(OverlayEdge.RIGHT, sm.endDrag(1050f, 800f))
        assertEquals(testBounds.maxX.toFloat(), sm.x, 0.01f)
    }

    @Test fun tapPlaysOnceThenResumes() {
        rnd.f = 0.1f
        runUntil(OverlayStateMachine.Mode.SIT)
        sm.tap()
        assertSame(OverlaySprites.TAP, sm.frame().clip)
        run(OverlaySprites.TAP.durationMs)
        assertEquals(OverlayStateMachine.Mode.SIT, sm.mode)
    }

    @Test fun aLongGapNeverTeleportsHer() {
        rnd.f = 0.9f
        runUntil(OverlayStateMachine.Mode.WALK)
        val x = sm.x
        sm.tick(60_000, idle)
        assertTrue(sm.x - x <= sm.walkSpeedPxPerMs() * OverlayStateMachine.MAX_STEP_MS + 0.5f)
    }

    @Test fun boundsChangeKeepsHerOnScreen() {
        rnd.f = 1.0f
        runUntil(OverlayStateMachine.Mode.TURN)
        sm.updateBounds(testBounds.copy(screenW = 600, floorY = 1500)) // rotation / keyboard up
        assertTrue(sm.x <= 600 - 192)
        assertEquals(1500 - sm.frame().clip.anchorY, sm.frame().y)
    }

    // ---- K8: the keyboard ----

    private val keyboardUp = testBounds.copy(floorY = 1500) // restFloorY stays 2337

    @Test fun onTheFloorSheRidesUpWithTheKeyboardAndBackDown() {
        val before = sm.frame().y
        sm.updateBounds(keyboardUp)
        assertEquals(1500 - sm.frame().clip.anchorY, sm.frame().y)
        sm.updateBounds(testBounds)
        assertEquals(before, sm.frame().y)
    }

    @Test fun onASideEdgeTheSavedSpotIsRestoredExactlyWhenTheKeyboardCloses() {
        sm.startDrag(10f, 2000f)
        sm.endDrag(10f, 2000f)
        assertEquals(OverlayEdge.LEFT, sm.edge)
        val saved = sm.savedSideFloorY
        val before = sm.frame().y
        sm.updateBounds(keyboardUp)
        assertEquals(1500f, sm.floorY)
        assertEquals("the keyboard never changes the saved spot", saved, sm.savedSideFloorY)
        sm.updateBounds(testBounds)
        assertEquals(before, sm.frame().y)
    }

    @Test fun aDragWhileTheKeyboardIsUpIsKeptWhenItCloses() {
        sm.updateBounds(keyboardUp)
        sm.startDrag(10f, 900f)
        sm.endDrag(10f, 900f)
        assertEquals(OverlayEdge.LEFT, sm.edge)
        val dropped = sm.frame().y
        sm.updateBounds(testBounds)
        assertEquals(dropped, sm.frame().y)
    }

    @Test fun whileHeldTheKeyboardDoesNotMoveHer() {
        sm.startDrag(500f, 1000f)
        val held = sm.frame()
        sm.updateBounds(keyboardUp)
        assertEquals(held.x, sm.frame().x)
        assertEquals(held.y, sm.frame().y)
    }
}
