package com.kokannadian.companion.app.overlay

import kotlin.math.max
import kotlin.math.min

/**
 * Whether the soft keyboard (any app's) is showing, and how far up from the screen bottom it reaches ([bottomPx], in
 * screen px, so it includes the navigation bar area it covers). [HIDDEN] when it's down or we can't tell.
 */
data class ImeState(
    val visible: Boolean,
    val bottomPx: Int,
) {
    /** The part of the screen bottom the keyboard takes; 0 while hidden. */
    val coveredPx: Int get() = if (visible) bottomPx.coerceAtLeast(0) else 0

    companion object {
        val HIDDEN = ImeState(visible = false, bottomPx = 0)
    }
}

/**
 * K8: Maya moves up out of the keyboard's way and comes back down when it closes. Pure, so it's unit-tested
 * (OverlayImeAvoidanceTest); OverlayService feeds it the screen, the keyboard ([ImeState]) and the saved position.
 *
 * Positions are "feet lines" in screen px: the line her clip's anchor stands on (see [OverlayGeometry.windowYOnFloor]).
 * - **Bottom edge:** she stands on the floor. [floorY] is the screen bottom minus the navigation bar, lifted to the
 *   keyboard's top while it shows. Closing it puts the floor (and her) back exactly where it was.
 * - **Side edge:** the user's drop height is **saved** as-is ([savedFeetYForDrop]) and never changed by the keyboard.
 *   [targetFeetY] only lifts what is drawn while the keyboard would cover her, so closing it restores the saved line
 *   exactly. A drop made while the keyboard is up is saved where she was dropped (it's above the keyboard), so closing
 *   the keyboard doesn't move her: nothing fights the user's drag.
 * - She is never pushed above the status bar: on a very short screen (a landscape keyboard) she stops as high as she
 *   fits, [minFeetY], even if that overlaps the keyboard's top. The keyboard draws above her window there; she is not
 *   focusable and passes nothing to the keys.
 */
object OverlayImeAvoidance {
    /** The floor line: above the navigation bar and (while it shows) the keyboard; never so high she'd leave the screen. */
    fun floorY(
        screenH: Int,
        navBottom: Int,
        ime: ImeState,
        topY: Int,
        winH: Int,
    ): Int = max(screenH - max(navBottom, ime.coveredPx), minFloorY(topY, winH))

    /** Highest floor that still fits her whole window under the status bar. */
    fun minFloorY(
        topY: Int,
        winH: Int,
    ): Int = topY + winH

    /** Highest side-edge feet line (her head stays under the status bar), as the state machine has always used. */
    fun minFeetY(b: OverlayBounds): Float = b.topY + b.winH * SIDE_MIN_FEET_FRACTION

    /** The side-edge line a drop at feet line [feetY] saves: on screen and above whatever floor is current. */
    fun savedFeetYForDrop(
        feetY: Float,
        b: OverlayBounds,
    ): Float = feetY.coerceIn(minFeetY(b), max(minFeetY(b), b.floorY.toFloat()))

    /** A saved side line kept valid for new screen bounds (rotation), ignoring the keyboard so it can be restored. */
    fun keepSaved(
        savedFeetY: Float,
        b: OverlayBounds,
    ): Float = savedFeetY.coerceIn(minFeetY(b), max(minFeetY(b), b.restFloorY.toFloat()))

    /** The line to draw her on: the saved one, lifted only as far as the keyboard needs; never off the top. */
    fun targetFeetY(
        edge: OverlayEdge,
        savedFeetY: Float,
        b: OverlayBounds,
    ): Float =
        when (edge) {
            OverlayEdge.BOTTOM -> b.floorY.toFloat()
            OverlayEdge.LEFT, OverlayEdge.RIGHT -> min(savedFeetY, b.floorY.toFloat()).coerceAtLeast(minFeetY(b))
        }

    /**
     * Everything at once (what the task spec asks of this class): the window top-left to draw her at for a screen
     * [screenH] high with a [navBottom] navigation bar and status bar [topY], the keyboard [ime], her window [winW] x
     * [winH] at [savedX] on [edge] with [savedFeetY] (side edges), for a clip anchored at [anchorY] body px.
     */
    fun target(
        screenW: Int,
        screenH: Int,
        navBottom: Int,
        topY: Int,
        ime: ImeState,
        winW: Int,
        winH: Int,
        edge: OverlayEdge,
        savedX: Float,
        savedFeetY: Float,
        anchorY: Int,
    ): OverlayPoint {
        val rest = floorY(screenH, navBottom, ImeState.HIDDEN, topY, winH)
        val b =
            OverlayBounds(
                screenW = screenW,
                screenH = screenH,
                floorY = floorY(screenH, navBottom, ime, topY, winH),
                winW = winW,
                winH = winH,
                topY = topY,
                restFloorY = rest,
            )
        val x =
            when (edge) {
                OverlayEdge.LEFT -> 0
                OverlayEdge.RIGHT -> b.maxX
                OverlayEdge.BOTTOM -> savedX.toInt().coerceIn(0, b.maxX)
            }
        val feet = targetFeetY(edge, keepSaved(savedFeetY, b), b)
        return OverlayPoint(x, OverlayGeometry.windowYOnFloor(feet, anchorY, b.scale))
    }

    /** Her head stays under the status bar on a side edge: feet at least this much of her height below it. */
    const val SIDE_MIN_FEET_FRACTION = 0.9f
}

/**
 * Reading the keyboard from what an overlay can see. A TYPE_APPLICATION_OVERLAY window doesn't get the focused app's
 * IME insets, and Maya's own window (FLAG_NOT_FOCUSABLE, above the keyboard) usually gets none at all. So OverlayService
 * adds a transparent, untouchable 1 px wide, full-height **probe** window with FLAG_ALT_FOCUSABLE_IM (placed behind
 * the keyboard like a window that uses it) and SOFT_INPUT_ADJUST_RESIZE, and reads it two ways:
 * - Android 11+ (API 30): the probe's root WindowInsets, `isVisible(ime())` and `getInsets(ime()).bottom`.
 * - Every API: the probe's visible display frame (`getWindowVisibleDisplayFrame`), whose bottom is the keyboard's top
 *   when the keyboard shows.
 * Neither is guaranteed on every phone or keyboard app (K8). When neither says anything, Maya simply stays where she is
 * (the pre-K8 behaviour), which is the graceful fallback.
 */
object OverlayImeSignal {
    /**
     * The keyboard from the probe. [insetsVisible]/[insetsBottom]: API 30+ insets (null below API 30 or not delivered);
     * [visibleFrameBottom]: the probe's visible frame bottom in screen px (null if unknown). A frame cut shorter than
     * the navigation bar by at least [minImePx] counts as a keyboard (smaller changes are bars, not keyboards).
     */
    fun fromProbe(
        insetsVisible: Boolean?,
        insetsBottom: Int,
        visibleFrameBottom: Int?,
        screenH: Int,
        navBottom: Int,
        minImePx: Int,
    ): ImeState {
        if (insetsVisible == true && insetsBottom >= minImePx) return ImeState(visible = true, bottomPx = insetsBottom)
        val fromFrame = visibleFrameBottom?.let { screenH - it } ?: 0
        if (fromFrame >= navBottom + minImePx && visibleFrameBottom!! > 0) return ImeState(visible = true, bottomPx = fromFrame)
        return ImeState.HIDDEN
    }

    /** Several readers (the probe, Maya's own window): the keyboard shows if any sees it, as tall as the tallest. */
    fun combine(vararg states: ImeState): ImeState =
        states
            .filter { it.visible && it.bottomPx > 0 }
            .maxByOrNull { it.bottomPx }
            ?.let { ImeState(visible = true, bottomPx = it.bottomPx) }
            ?: ImeState.HIDDEN
}
