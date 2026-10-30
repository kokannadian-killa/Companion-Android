package com.kokannadian.companion.app.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Shown while [com.kokannadian.companion.chat.ChatUiState.typing] is set: the model is generating and the safety filters
 * are checking the whole reply, so nothing of the reply is on screen yet (docs/COMPLIANCE.md, "Real-model safety
 * checks"). Three pulsing dots in her bubble's place, so the chat doesn't look frozen. Not a message: it is never
 * recorded, reported, spoken or sent to the model.
 */
@Composable
fun TypingBubble(
    companionName: String,
    modifier: Modifier = Modifier,
) {
    val phase by rememberInfiniteTransition(label = "typing")
        .animateFloat(
            initialValue = 0f,
            targetValue = TypingDots.COUNT.toFloat(),
            animationSpec = infiniteRepeatable(tween(TypingDots.CYCLE_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "typing-phase",
        )
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier =
                Modifier
                    .testTag(TypingDots.TEST_TAG)
                    .semantics {
                        contentDescription = TypingDots.label(companionName)
                        liveRegion = LiveRegionMode.Polite
                    },
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(TypingDots.COUNT) { i ->
                    Box(
                        Modifier
                            .size(8.dp)
                            .alpha(TypingDots.alpha(phase, i))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                    )
                }
            }
        }
    }
}

/** The typing bubble's pure parts, so they can be tested without a UI. */
object TypingDots {
    const val COUNT = 3
    const val CYCLE_MS = 1_200
    const val TEST_TAG = "typing-indicator"
    const val MIN_ALPHA = 0.3f

    /** What TalkBack reads (a polite live region, so it's announced once, not on every frame). */
    fun label(companionName: String): String = "$companionName is typing"

    /** Dot [index] is brightest when [phase] (0 until [COUNT]) passes over it, dimmest one dot later. */
    fun alpha(
        phase: Float,
        index: Int,
    ): Float {
        val d = ((phase - index) % COUNT + COUNT) % COUNT // 0 when the wave is on this dot
        val glow = (1f - d).coerceIn(0f, 1f)
        return MIN_ALPHA + (1f - MIN_ALPHA) * glow
    }
}
