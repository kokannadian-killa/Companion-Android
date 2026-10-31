package com.kokannadian.companion.app.overlay

import kotlin.random.Random

/** Random that always returns [f] from nextFloat and the minimum from nextLong(until) (shortest STAND/SIT). */
class FixedRandom(
    var f: Float,
) : Random() {
    override fun nextBits(bitCount: Int): Int = 0

    override fun nextFloat(): Float = f

    override fun nextLong(until: Long): Long = 0
}

/** 1080x2400 screen, nav bar 63 px, Maya 192x256 px (scale 1.0, so body px == screen px). */
val testBounds = OverlayBounds(screenW = 1080, screenH = 2400, floorY = 2337, winW = 192, winH = 256, topY = 80)

/** The K8 keyboard probe window (FLAG_ALT_FOCUSABLE_IM + FLAG_NOT_TOUCHABLE, alpha 0), not one the user sees. */
internal fun isImeProbe(v: android.view.View): Boolean {
    val lp = v.layoutParams as? android.view.WindowManager.LayoutParams ?: return false
    return lp.flags and android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM != 0
}
