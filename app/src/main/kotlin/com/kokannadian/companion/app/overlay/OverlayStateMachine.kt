package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.avatar.OverlayClip
import com.kokannadian.companion.avatar.OverlaySpriteSet
import com.kokannadian.companion.avatar.OverlaySpriteSets
import com.kokannadian.companion.avatar.OverlaySprites
import com.kokannadian.companion.core.avatar.AvatarState
import kotlin.random.Random

/**
 * What drives the pose besides her own wandering, read on every tick.
 *
 * @param mood [com.kokannadian.companion.core.overlay.OverlayHooks.mood] (Voice's LISTENING/THINKING/TALKING), wins.
 * @param resting `restingState(..., overlayVisible = true, approvalPending = …)`: ASKING while an approval card is
 *   pending, SLEEPY_OVERLAY after 2 min idle or at night, IDLE otherwise (then she wanders).
 * @param walking false in Battery Saver: she only stands and sits.
 */
data class OverlayEnv(
    val mood: AvatarState? = null,
    val resting: AvatarState = AvatarState.IDLE,
    val walking: Boolean = true,
)

/** One rendered frame: the clip, its frame index and the window's top-left. */
data class OverlayFrame(
    val clip: OverlayClip,
    val frame: Int,
    val x: Int,
    val y: Int,
)

/**
 * Maya's home-screen behaviour, pure Kotlin (injected [random], time comes in through [tick]).
 *
 * ```
 * STAND (3-8 s) --25%--> SIT (8-20 s) --> STAND
 *   |  else pick a target x on the floor; facing the wrong way? TURN (turn strip, 0.5 s) first
 *   v
 * WALK_LEFT / WALK_RIGHT (9 body px per frame at 12 fps) --target reached--> STAND
 *   '--hit a screen end--> TURN --> walk back
 * OVERRIDE: mood override (Voice) > ASKING (approval pending) > SLEEPY_OVERLAY (2 min idle / 23-06): she stops and plays it
 * HELD while dragged (any state) --release--> snap to the nearest edge (bottom by default) --> STAND
 * TAP one-shot on tap, then back to what she was doing
 * ```
 * On a side edge (LEFT/RIGHT) she doesn't walk (the art walks horizontally); she stands and sits there instead.
 */
class OverlayStateMachine(
    bounds: OverlayBounds,
    private val random: Random = Random.Default,
    /** The selected companion's art ([OverlaySpriteSets.forCompanion]); swapped live when the user switches. */
    var sprites: OverlaySpriteSet = OverlaySpriteSets.MAYA,
) {
    enum class Mode { STAND, WALK, TURN, SIT, OVERRIDE, HELD, TAP }

    var bounds: OverlayBounds = bounds
        private set

    var mode: Mode = Mode.STAND
        private set

    var edge: OverlayEdge = OverlayEdge.BOTTOM
        private set

    var facingRight: Boolean = true
        private set

    /** Window left, screen px. */
    var x: Float = bounds.maxX / 2f
        private set

    /**
     * The user's saved floor line on a side edge (on BOTTOM the floor is [OverlayBounds.floorY]). The keyboard never
     * changes it (K8): [floorY] lifts only what is drawn, so it is restored exactly when the keyboard closes.
     */
    private var sideFloorY: Float = bounds.floorY.toFloat()

    private var elapsed = 0L
    private var duration = 0L
    private var targetX = x
    private var turnToRight = true
    private var overrideState: AvatarState? = null
    private var fingerX = 0f
    private var fingerY = 0f
    private var beforeTap: Mode = Mode.STAND
    private var beforeTapElapsed = 0L

    init {
        enter(Mode.STAND)
    }

    /** Current floor line (screen px) the anchor of her clip sits on. */
    val floorY: Float get() = OverlayImeAvoidance.targetFeetY(edge, sideFloorY, bounds)

    /** The saved side-edge line (tests): unchanged by the keyboard. */
    internal val savedSideFloorY: Float get() = sideFloorY

    /** The state she is showing as an [AvatarState] (TURN/TAP report what they animate between). */
    val state: AvatarState
        get() =
            when (mode) {
                Mode.STAND, Mode.TURN, Mode.TAP -> AvatarState.STAND
                Mode.WALK -> if (facingRight) AvatarState.WALK_RIGHT else AvatarState.WALK_LEFT
                Mode.SIT -> AvatarState.SIT
                Mode.OVERRIDE -> overrideState ?: AvatarState.STAND
                Mode.HELD -> AvatarState.HELD
            }

    fun updateBounds(b: OverlayBounds) {
        bounds = b
        x = x.coerceIn(0f, b.maxX.toFloat())
        if (edge == OverlayEdge.LEFT) x = 0f
        if (edge == OverlayEdge.RIGHT) x = b.maxX.toFloat()
        sideFloorY = OverlayImeAvoidance.keepSaved(sideFloorY, b) // not clamped to the keyboard: restored when it closes
        targetX = targetX.coerceIn(0f, b.maxX.toFloat())
    }

    /** Advance by [dtMs] (clamped to 250 ms so a resumed ticker never teleports her) and return the frame to draw. */
    fun tick(
        dtMs: Long,
        env: OverlayEnv,
    ): OverlayFrame {
        val dt = dtMs.coerceIn(0, MAX_STEP_MS)
        elapsed += dt
        when (mode) {
            Mode.HELD -> Unit
            Mode.TAP ->
                if (elapsed >= sprites.tap.durationMs) {
                    mode = beforeTap
                    elapsed = beforeTapElapsed
                }
            else -> step(dt, env)
        }
        return frame()
    }

    private fun step(
        dt: Long,
        env: OverlayEnv,
    ) {
        val override = env.mood ?: env.resting.takeIf { it != AvatarState.IDLE }
        if (override != null) {
            if (mode != Mode.OVERRIDE || overrideState != override) {
                overrideState = override
                enter(Mode.OVERRIDE)
            }
            return
        }
        if (mode == Mode.OVERRIDE) {
            overrideState = null
            enter(Mode.STAND)
            return
        }
        val canWalk = env.walking && edge == OverlayEdge.BOTTOM
        when (mode) {
            Mode.STAND -> if (elapsed >= duration) afterStand(canWalk)
            Mode.SIT -> if (elapsed >= duration) enter(Mode.STAND)
            Mode.TURN ->
                if (elapsed >= turnClip().durationMs) {
                    facingRight = turnToRight
                    if (canWalk) enter(Mode.WALK) else enter(Mode.STAND)
                }
            Mode.WALK -> walk(dt, canWalk)
            else -> Unit
        }
    }

    private fun afterStand(canWalk: Boolean) {
        if (random.nextFloat() < SIT_CHANCE) {
            enter(Mode.SIT)
            return
        }
        if (!canWalk) {
            enter(Mode.STAND)
            return
        }
        targetX = random.nextFloat() * bounds.maxX
        val right = targetX > x
        if (right == facingRight) enter(Mode.WALK) else startTurn(right)
    }

    private fun walk(
        dt: Long,
        canWalk: Boolean,
    ) {
        if (!canWalk) {
            enter(Mode.STAND)
            return
        }
        val dx = walkSpeedPxPerMs() * dt
        x += if (facingRight) dx else -dx
        val max = bounds.maxX.toFloat()
        when {
            x >= max && facingRight -> {
                x = max
                targetX = random.nextFloat() * max * 0.5f
                startTurn(false)
            }
            x <= 0f && !facingRight -> {
                x = 0f
                targetX = max * (0.5f + random.nextFloat() * 0.5f)
                startTurn(true)
            }
            (facingRight && x >= targetX) || (!facingRight && x <= targetX) -> enter(Mode.STAND)
        }
    }

    /** Screen px per ms: [OverlaySprites.WALK_PX_PER_FRAME] body px per frame at 12 fps, scaled to the window. */
    fun walkSpeedPxPerMs(): Float = OverlaySprites.WALK_PX_PER_FRAME * WALK_FPS * bounds.scale / 1000f

    private fun startTurn(toRight: Boolean) {
        turnToRight = toRight
        enter(Mode.TURN)
    }

    private fun turnClip(): OverlayClip = if (turnToRight) sprites.turnToRight else sprites.turnToLeft

    private fun enter(m: Mode) {
        mode = m
        elapsed = 0
        duration =
            when (m) {
                Mode.STAND -> STAND_MIN_MS + random.nextLong(STAND_SPREAD_MS)
                Mode.SIT -> SIT_MIN_MS + random.nextLong(SIT_SPREAD_MS)
                else -> 0
            }
    }

    /** The finger grabbed her (drag started). */
    fun startDrag(
        fx: Float,
        fy: Float,
    ) {
        fingerX = fx
        fingerY = fy
        enter(Mode.HELD)
    }

    fun drag(
        fx: Float,
        fy: Float,
    ) {
        fingerX = fx
        fingerY = fy
    }

    /** Released at ([fx], [fy]): snap to the nearest edge and stand there. Returns that edge. */
    fun endDrag(
        fx: Float,
        fy: Float,
    ): OverlayEdge {
        val s = bounds.scale
        val held = OverlayGeometry.heldWindowPos(fx, fy, s)
        val cx = held.x + bounds.winW / 2f
        val cy = held.y + bounds.winH / 2f
        edge = OverlayGeometry.nearestEdge(cx, cy, bounds)
        x =
            when (edge) {
                OverlayEdge.LEFT -> 0f
                OverlayEdge.RIGHT -> bounds.maxX.toFloat()
                OverlayEdge.BOTTOM -> held.x.toFloat().coerceIn(0f, bounds.maxX.toFloat())
            }
        if (edge == OverlayEdge.LEFT) facingRight = true
        if (edge == OverlayEdge.RIGHT) facingRight = false
        // Dropped while the keyboard is up: saved right where she was dropped, so closing it doesn't move her.
        sideFloorY = OverlayImeAvoidance.savedFeetYForDrop(held.y + OverlaySprites.FEET_Y * s, bounds)
        overrideState = null
        enter(Mode.STAND)
        return edge
    }

    /** Single tap: the one-shot hop, then back to what she was doing. */
    fun tap() {
        if (mode == Mode.HELD || mode == Mode.TAP) return
        beforeTap = mode
        beforeTapElapsed = elapsed
        mode = Mode.TAP
        elapsed = 0
    }

    /** The current frame without advancing time. */
    fun frame(): OverlayFrame {
        val clip =
            when (mode) {
                Mode.STAND -> sprites.forState(AvatarState.STAND)
                Mode.WALK -> sprites.forState(if (facingRight) AvatarState.WALK_RIGHT else AvatarState.WALK_LEFT)
                Mode.TURN -> turnClip()
                Mode.SIT -> sprites.forState(AvatarState.SIT)
                Mode.OVERRIDE -> sprites.forState(overrideState ?: AvatarState.STAND)
                Mode.HELD -> sprites.forState(AvatarState.HELD)
                Mode.TAP -> sprites.tap
            }
        val s = bounds.scale
        if (mode == Mode.HELD) {
            val p = OverlayGeometry.heldWindowPos(fingerX, fingerY, s)
            return OverlayFrame(clip, clip.frameAt(elapsed), p.x, p.y)
        }
        return OverlayFrame(clip, clip.frameAt(elapsed), x.toInt(), OverlayGeometry.windowYOnFloor(floorY, clip.anchorY, s))
    }

    companion object {
        const val WALK_FPS = 12
        const val MAX_STEP_MS = 250L
        const val STAND_MIN_MS = 3_000L
        const val STAND_SPREAD_MS = 5_000L
        const val SIT_MIN_MS = 8_000L
        const val SIT_SPREAD_MS = 12_000L
        const val SIT_CHANCE = 0.25f
    }
}
