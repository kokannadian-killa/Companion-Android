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
