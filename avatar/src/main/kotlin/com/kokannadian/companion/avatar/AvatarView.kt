package com.kokannadian.companion.avatar

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.core.avatar.AvatarState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** One horizontal sprite strip in assets/sprites. */
internal data class SpriteStrip(
    val asset: String,
    val frames: Int,
    val fps: Int,
)

/** Frame size of every strip (see assets/sprites/avatar_sprites.json). */
internal const val FRAME_W = 384
internal const val FRAME_H = 512
internal val IDLE_STRIP = SpriteStrip("sprites/avatar_idle.png", frames = 12, fps = 8)
internal val TALK_STRIP = SpriteStrip("sprites/avatar_talk.png", frames = 8, fps = 10)
internal val THINK_STRIP = SpriteStrip("sprites/avatar_think.png", frames = 12, fps = 6)
internal val CELEBRATE_STRIP = SpriteStrip("sprites/avatar_celebrate.png", frames = 10, fps = 12)
internal val CONCERNED_STRIP = SpriteStrip("sprites/avatar_concerned.png", frames = 10, fps = 8)
internal val SLEEPY_STRIP = SpriteStrip("sprites/avatar_sleepy.png", frames = 16, fps = 6)
internal val WAVE_STRIP = SpriteStrip("sprites/avatar_wave.png", frames = 12, fps = 10)

/** Picks the loop for a state. States without their own art yet fall back to idle. */
internal fun stripFor(state: AvatarState): SpriteStrip =
    when (state) {
        AvatarState.TALKING -> TALK_STRIP
        AvatarState.THINKING -> THINK_STRIP
        AvatarState.CELEBRATE, AvatarState.HAPPY -> CELEBRATE_STRIP
        AvatarState.CONCERNED, AvatarState.CONFUSED -> CONCERNED_STRIP
        AvatarState.SLEEPY -> SLEEPY_STRIP
        AvatarState.WAVE -> WAVE_STRIP
        AvatarState.IDLE, AvatarState.LISTENING -> IDLE_STRIP
    }

private fun loadStrip(
    context: Context,
    strip: SpriteStrip,
): ImageBitmap? =
    runCatching {
        context.assets
            .open(strip.asset)
            .use { BitmapFactory.decodeStream(it) }
            ?.asImageBitmap()
    }.getOrNull()

/**
 * Animated SFW companion avatar. Loops the strip for [state]: idle, talk, think, celebrate, concerned, sleepy or wave.
 * Art is original (see design/ART-LICENSES.md).
 */
@Composable
fun AvatarView(
    state: AvatarState,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
) {
    val context = LocalContext.current
    val strip = stripFor(state)
    // Only the current strip is decoded (~9 MB each), so memory stays flat as states change.
    val bitmap = remember(strip) { loadStrip(context, strip) }
    var frame by remember { mutableIntStateOf(0) }
    val animate = !LocalInspectionMode.current
    LaunchedEffect(strip, animate) {
        frame = 0
        if (!animate) return@LaunchedEffect
        val stepMs = 1000L / strip.fps
        while (true) {
            delay(stepMs)
            frame = (frame + 1) % strip.frames
        }
    }
    val heightDp = size
    val widthDp = size * (FRAME_W.toFloat() / FRAME_H)
    Canvas(modifier.size(width = widthDp, height = heightDp)) {
        val bmp = bitmap ?: return@Canvas
        drawImage(
            image = bmp,
            srcOffset = IntOffset(frame * FRAME_W, 0),
            srcSize = IntSize(FRAME_W, FRAME_H),
            dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
}

@Preview
@Composable
private fun AvatarIdlePreview() = AvatarView(AvatarState.IDLE, size = 240.dp)

@Preview
@Composable
private fun AvatarTalkingPreview() = AvatarView(AvatarState.TALKING, size = 240.dp)

@Preview
@Composable
private fun AvatarThinkingPreview() = AvatarView(AvatarState.THINKING, size = 240.dp)

@Preview
@Composable
private fun AvatarCelebratePreview() = AvatarView(AvatarState.CELEBRATE, size = 240.dp)

@Preview
@Composable
private fun AvatarConcernedPreview() = AvatarView(AvatarState.CONCERNED, size = 240.dp)

@Preview
@Composable
private fun AvatarSleepyPreview() = AvatarView(AvatarState.SLEEPY, size = 240.dp)

@Preview
@Composable
private fun AvatarWavePreview() = AvatarView(AvatarState.WAVE, size = 240.dp)
