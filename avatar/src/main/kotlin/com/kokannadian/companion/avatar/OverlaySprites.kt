package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState

/**
 * One animation the floating overlay can play. Pure data (no Android types), so the overlay's state machine is
 * JVM-testable. [anchorY] is the line (px in a 256 px tall body frame) that sits on the floor/edge she stands on:
 * feet for standing poses, the seat line for SIT and SLEEPY_OVERLAY, the frame bottom for the half-body chat moods.
 */
class OverlayClip internal constructor(
    internal val strip: SpriteStrip,
    val name: String,
    /** Play frames last-to-first (the turn strip right to left). */
    val reversed: Boolean = false,
    /** false = one-shot: hold the last frame; the caller moves on after [durationMs]. */
    val loop: Boolean = true,
    val anchorY: Int = OverlaySprites.FEET_Y,
) {
    val frames: Int get() = strip.frames
    val fps: Int get() = strip.fps

    /** Full-body 192x256 art (true) or a half-body 384x512 chat mood (false). Both are 3:4. */
    val isBody: Boolean get() = strip.frameW == BODY_FRAME_W

    /** One pass through the strip. */
    val durationMs: Long get() = frames * 1000L / fps

    /** Frame to show [elapsedMs] after the clip started (already reversed if [reversed]). */
    fun frameAt(elapsedMs: Long): Int {
        val raw = (elapsedMs.coerceAtLeast(0) * fps / 1000).toInt()
        val i = if (loop) raw % frames else raw.coerceAtMost(frames - 1)
        return if (reversed) frames - 1 - i else i
    }

    override fun toString(): String = "OverlayClip($name)"
}

/** The overlay's clips and the art's alignment points (all in 192x256 body-frame px). See avatar_sprites.json. */
object OverlaySprites {
    const val FRAME_W = BODY_FRAME_W
    const val FRAME_H = BODY_FRAME_H

    /** Feet line in every standing body frame. */
    const val FEET_Y = 250

    /** Horizontal centre of the body in every frame. */
    const val CENTER_X = 96

    /** Seat line of SIT and SLEEPY_OVERLAY: aligned with the screen edge she sits on. */
    const val SEAT_Y = SIT_SEAT_Y

    /** Point in HELD frames that is pinned to the finger. */
    const val GRAB_X = HELD_GRAB_X
    const val GRAB_Y = HELD_GRAB_Y

    /** Walk cycles are in place: move the window this many body px per frame (at 12 fps). */
    const val WALK_PX_PER_FRAME = 9

    /** Half-body chat strips have no feet; their bottom edge sits on the floor. */
    private const val BOTTOM_Y = BODY_FRAME_H

    /** Left-facing to right-facing turn (5 frames, 10 fps, one-shot). */
    val TURN_TO_RIGHT = OverlayClip(TURN_STRIP, "turn_to_right", loop = false)

    /** Right-facing to left-facing: the turn strip reversed. */
    val TURN_TO_LEFT = OverlayClip(TURN_STRIP, "turn_to_left", reversed = true, loop = false)

    /** Tap reaction (6 frames, 12 fps, one-shot). */
    val TAP = OverlayClip(TAP_STRIP, "tap", loop = false)

    private val byState: Map<AvatarState, OverlayClip> =
        AvatarState.entries.associateWith { state ->
            val strip = stripFor(state)
            val anchor =
                when {
                    state == AvatarState.SIT || state == AvatarState.SLEEPY_OVERLAY -> SIT_SEAT_Y
                    strip.frameW != BODY_FRAME_W -> BOTTOM_Y
                    else -> FEET_Y
                }
            OverlayClip(strip, state.name.lowercase(), anchorY = anchor)
        }

    /** The looping clip for [state] (chat moods without body art use their half-body strip). */
    fun forState(state: AvatarState): OverlayClip = byState.getValue(state)
}
