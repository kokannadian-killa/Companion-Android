package com.kokannadian.companion.avatar

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.core.avatar.AvatarState

/** Placeholder SFW avatar: a breathing face. Art & Branding replaces with real sprite/rig animation. */
@Composable
fun AvatarView(state: AvatarState, modifier: Modifier = Modifier, size: Dp = 160.dp) {
    val t = rememberInfiniteTransition(label = "breath")
    val speed = if (state == AvatarState.TALKING) 300 else 1600
    val scale by t.animateFloat(
        initialValue = 0.94f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(speed, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )
    val tint = when (state) {
        AvatarState.HAPPY -> Color(0xFFFFB3C7)
        AvatarState.THINKING, AvatarState.CONFUSED -> Color(0xFFC7B8FF)
        AvatarState.LISTENING -> Color(0xFFB3E5FF)
        else -> Color(0xFFFFD1DC)
    }
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2 * scale
        drawCircle(tint, r)
        val eyeY = center.y - r * 0.15f
        drawCircle(Color(0xFF3A2A3A), r * 0.08f, Offset(center.x - r * 0.3f, eyeY))
        drawCircle(Color(0xFF3A2A3A), r * 0.08f, Offset(center.x + r * 0.3f, eyeY))
        val mouthH = if (state == AvatarState.TALKING) r * 0.12f * scale else r * 0.04f
        drawOval(Color(0xFF8A3A55), Offset(center.x - r * 0.15f, center.y + r * 0.3f), androidx.compose.ui.geometry.Size(r * 0.3f, mouthH))
    }
}

@Preview
@Composable
private fun AvatarPreview() = AvatarView(AvatarState.IDLE)
