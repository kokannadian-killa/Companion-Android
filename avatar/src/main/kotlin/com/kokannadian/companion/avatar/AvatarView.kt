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

/** One horizontal sprite strip in assets/sprites; [frameW] x [frameH] is the size of one frame. */
internal data class SpriteStrip(
    val asset: String,
    val frames: Int,
    val fps: Int,
    val frameW: Int = FRAME_W,
    val frameH: Int = FRAME_H,
)

/** Frame size of the half-body chat strips (see assets/sprites/avatar_sprites.json). */
internal const val FRAME_W = 384
internal const val FRAME_H = 512

/** Frame size of the full-body overlay strips (walk, turn, stand, sit, tap, held, asking, sleepy overlay). */
internal const val BODY_FRAME_W = 192
internal const val BODY_FRAME_H = 256
internal val IDLE_STRIP = SpriteStrip("sprites/avatar_idle.png", frames = 12, fps = 8)
internal val TALK_STRIP = SpriteStrip("sprites/avatar_talk.png", frames = 8, fps = 10)
internal val THINK_STRIP = SpriteStrip("sprites/avatar_think.png", frames = 12, fps = 6)
internal val CELEBRATE_STRIP = SpriteStrip("sprites/avatar_celebrate.png", frames = 10, fps = 12)
internal val CONCERNED_STRIP = SpriteStrip("sprites/avatar_concerned.png", frames = 10, fps = 8)
internal val SLEEPY_STRIP = SpriteStrip("sprites/avatar_sleepy.png", frames = 16, fps = 6)
internal val WAVE_STRIP = SpriteStrip("sprites/avatar_wave.png", frames = 12, fps = 10)
internal val WALK_LEFT_STRIP = bodyStrip("sprites/avatar_walk_left.png", frames = 10, fps = 12)
internal val WALK_RIGHT_STRIP = bodyStrip("sprites/avatar_walk_right.png", frames = 10, fps = 12)
internal val STAND_STRIP = bodyStrip("sprites/avatar_stand.png", frames = 12, fps = 8)
internal val SIT_STRIP = bodyStrip("sprites/avatar_sit.png", frames = 12, fps = 6)
internal val HELD_STRIP = bodyStrip("sprites/avatar_held.png", frames = 8, fps = 8)
internal val ASKING_STRIP = bodyStrip("sprites/avatar_asking.png", frames = 8, fps = 8)
internal val SLEEPY_OVERLAY_STRIP = bodyStrip("sprites/avatar_sleepy_overlay.png", frames = 12, fps = 4)

/** One-shot tap reaction (a little hop with sparkles). Not tied to a state: play it once, then return to the current one. */
internal val TAP_STRIP = bodyStrip("sprites/avatar_tap.png", frames = 6, fps = 12)

/**
 * Turn-around between walk directions: 0 faces left, 1 three-quarter left, 2 faces the viewer, 3 three-quarter right,
 * 4 faces right. Play it forward for left to right and backwards for right to left. Not tied to a state.
 */
internal val TURN_STRIP = bodyStrip("sprites/avatar_turn.png", frames = 5, fps = 10)

/** Ledge line in the sit frame (px from the top of a 256 px frame): align it with the screen edge she sits on. */
internal const val SIT_SEAT_Y = 155

/** Ledge line in the SLEEPY_OVERLAY frames; equal to [SIT_SEAT_Y] so SIT and SLEEPY_OVERLAY swap without a jump. */
internal const val SLEEPY_OVERLAY_SEAT_Y = SIT_SEAT_Y

/** Point the finger holds in every HELD frame (back of the hood collar), px in a 192x256 frame. The sway pivots here. */
internal const val HELD_GRAB_X = 96
internal const val HELD_GRAB_Y = 48

private fun bodyStrip(
    asset: String,
    frames: Int,
    fps: Int,
) = SpriteStrip(asset, frames, fps, frameW = BODY_FRAME_W, frameH = BODY_FRAME_H)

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
        AvatarState.WALK_LEFT -> WALK_LEFT_STRIP
        AvatarState.WALK_RIGHT -> WALK_RIGHT_STRIP
        AvatarState.STAND -> STAND_STRIP
        AvatarState.SIT -> SIT_STRIP
        AvatarState.HELD -> HELD_STRIP
        AvatarState.ASKING -> ASKING_STRIP
        AvatarState.SLEEPY_OVERLAY -> SLEEPY_OVERLAY_STRIP
    }

/** Every strip shipped in assets/sprites, including the stateless [TURN_STRIP] and [TAP_STRIP]. */
internal val ALL_STRIPS: List<SpriteStrip>
    get() = (AvatarState.entries.map(::stripFor) + TURN_STRIP + TAP_STRIP).distinct()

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

private fun loadGestureTable(context: Context): GestureAssetTable =
    runCatching {
        context.assets
            .open(GestureAssetTable.ASSET)
            .bufferedReader()
            .use { GestureAssetTable.parse(it.readText()) }
    }.getOrDefault(GestureAssetTable.EMPTY)

private fun assetExists(
    context: Context,
    asset: String,
): Boolean = runCatching { context.assets.open(asset).close() }.isSuccess

/**
 * Animated SFW companion avatar. Loops the strip for [state]: idle, talk, think, celebrate, concerned, sleepy or wave,
 * or the full-body overlay poses (walk left/right, stand, sit, held). [size] is the height; width follows the strip's frame.
 * Art is original (see design/ART-LICENSES.md).
 *
 * [companionId] (a [com.kokannadian.companion.core.companion.CompanionRoster] id) picks that companion's gesture art
 * through [CompanionGestures]; null (the default), Maya, or a companion behind the roster gate draw Maya's strips
 * exactly as before.
 */
@Composable
fun AvatarView(
    state: AvatarState,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    companionId: String? = null,
) {
    val context = LocalContext.current
    val strip =
        if (companionId == null) {
            stripFor(state)
        } else {
            val table = remember { loadGestureTable(context) }
            remember(state, companionId, table) {
                CompanionGestures.resolve(state, companionId, table, assetExists = { assetExists(context, it) }).strip
            }
        }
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
    val widthDp = size * (strip.frameW.toFloat() / strip.frameH)
    Canvas(modifier.size(width = widthDp, height = heightDp)) {
        val bmp = bitmap ?: return@Canvas
        drawImage(
            image = bmp,
            srcOffset = IntOffset(frame * strip.frameW, 0),
            srcSize = IntSize(strip.frameW, strip.frameH),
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

@Preview
@Composable
private fun AvatarWalkLeftPreview() = AvatarView(AvatarState.WALK_LEFT, size = 240.dp)

@Preview
@Composable
private fun AvatarSitPreview() = AvatarView(AvatarState.SIT, size = 240.dp)
