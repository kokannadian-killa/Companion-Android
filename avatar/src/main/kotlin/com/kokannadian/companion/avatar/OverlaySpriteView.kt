package com.kokannadian.companion.avatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View

/**
 * Lightweight sprite view for the home-screen overlay: draws one frame of an [OverlayClip] scaled to the view.
 * It has no clock of its own; the overlay service's single ticker calls [show]. Only the strips in use are decoded
 * (a small LRU of 3), and half-body chat strips are decoded at half size, so memory stays at a few MB.
 */
class OverlaySpriteView(
    context: Context,
) : View(context) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val src = Rect()
    private val dst = Rect()
    private val cache = LinkedHashMap<String, Bitmap?>(4, 0.75f, true)

    /** The clip on screen, or null before the first [show]. */
    var clip: OverlayClip? = null
        private set

    var frame = 0
        private set

    /** Shows [frameIndex] of [clip]; invalidates only when something changed. */
    fun show(
        clip: OverlayClip,
        frameIndex: Int,
    ) {
        val f = frameIndex.coerceIn(0, clip.frames - 1)
        if (clip === this.clip && f == frame) return
        this.clip = clip
        frame = f
        invalidate()
    }

    private fun bitmapFor(strip: SpriteStrip): Bitmap? {
        if (cache.containsKey(strip.asset)) return cache[strip.asset]
        val opts = BitmapFactory.Options().apply { inSampleSize = if (strip.frameW > BODY_FRAME_W) 2 else 1 }
        val bmp =
            runCatching {
                context.assets.open(strip.asset).use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
        cache[strip.asset] = bmp
        while (cache.size > MAX_CACHED) cache.remove(cache.keys.first())
        return bmp
    }

    override fun onDraw(canvas: Canvas) {
        val c = clip ?: return
        val bmp = bitmapFor(c.strip) ?: return
        val fw = bmp.width / c.frames
        src.set(frame * fw, 0, frame * fw + fw, bmp.height)
        dst.set(0, 0, width, height)
        canvas.drawBitmap(bmp, src, dst, paint)
    }

    /** Frees decoded strips (call when the overlay window is removed). */
    fun release() {
        cache.clear()
        clip = null
    }

    private companion object {
        const val MAX_CACHED = 3
    }
}
