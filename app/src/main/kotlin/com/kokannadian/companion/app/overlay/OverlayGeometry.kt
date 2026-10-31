package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.avatar.OverlaySprites
import kotlin.math.hypot

/** The screen edge Maya is on. She walks along BOTTOM; on LEFT/RIGHT she clings to the side and idles there. */
enum class OverlayEdge { BOTTOM, LEFT, RIGHT }

/**
 * Screen geometry for the overlay, in screen px. [floorY] is the bottom edge she stands on: the screen bottom minus the
 * navigation bar and (when showing) the keyboard, so she never covers either ([OverlayImeAvoidance]). The window is
 * exactly [winW] x [winH].
 */
data class OverlayBounds(
    val screenW: Int,
    val screenH: Int,
    val floorY: Int,
    val winW: Int,
    val winH: Int,
    /** Top inset (status bar): she is never placed above it. */
    val topY: Int = 0,
    /** The floor with the keyboard down (K8): where [floorY] goes back to, and the limit a saved side position keeps. */
    val restFloorY: Int = floorY,
) {
    /** Screen px per 192x256 body-frame px. */
    val scale: Float get() = winH.toFloat() / OverlaySprites.FRAME_H

    val maxX: Int get() = (screenW - winW).coerceAtLeast(0)
}

data class OverlayPoint(
    val x: Int,
    val y: Int,
)

object OverlayGeometry {
    /** A side edge only wins when her centre is within this fraction of the screen width from it. */
    const val SIDE_ZONE = 0.18f

    /**
     * The edge she snaps to when dropped with her window centre at ([cx], [cy]). Bottom by default: a side edge wins
     * only if she is in its [SIDE_ZONE] and closer to it than to the floor.
     */
    fun nearestEdge(
        cx: Float,
        cy: Float,
        b: OverlayBounds,
    ): OverlayEdge {
        val toBottom = b.floorY - cy
        val toLeft = cx
        val toRight = b.screenW - cx
        val zone = b.screenW * SIDE_ZONE
        return when {
            toLeft <= zone && toLeft < toBottom && toLeft <= toRight -> OverlayEdge.LEFT
            toRight <= zone && toRight < toBottom -> OverlayEdge.RIGHT
            else -> OverlayEdge.BOTTOM
        }
    }

    /** Window top for a clip whose [anchorY] line (body px) sits on [floorY]. */
    fun windowYOnFloor(
        floorY: Float,
        anchorY: Int,
        scale: Float,
    ): Int = (floorY - anchorY * scale).toInt()

    /** Window top-left while dragging, so the HELD grab point (96,48) is under the finger. */
    fun heldWindowPos(
        fingerX: Float,
        fingerY: Float,
        scale: Float,
    ): OverlayPoint = OverlayPoint((fingerX - OverlaySprites.GRAB_X * scale).toInt(), (fingerY - OverlaySprites.GRAB_Y * scale).toInt())

    /** True if the finger is on the "×" stop target centred at ([tx], [ty]). */
    fun overDismissTarget(
        fingerX: Float,
        fingerY: Float,
        tx: Float,
        ty: Float,
        radius: Float,
    ): Boolean = hypot(fingerX - tx, fingerY - ty) <= radius

    /** Speech bubble top-left: centred above Maya's window, clamped on screen; below her if there's no room above. */
    fun bubblePos(
        mayaX: Int,
        mayaY: Int,
        mayaW: Int,
        mayaH: Int,
        bubbleW: Int,
        bubbleH: Int,
        b: OverlayBounds,
        gap: Int,
    ): OverlayPoint {
        val x = (mayaX + mayaW / 2 - bubbleW / 2).coerceIn(0, (b.screenW - bubbleW).coerceAtLeast(0))
        val above = mayaY - gap - bubbleH
        val y = if (above >= b.topY) above else (mayaY + mayaH + gap).coerceAtMost((b.floorY - bubbleH).coerceAtLeast(b.topY))
        return OverlayPoint(x, y)
    }
}
