package com.kokannadian.companion.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

enum class BubbleSender { COMPANION, USER }

/** Colors for a bubble, read from the current scheme so light and dark both work. */
data class BubbleColors(
    val container: Color,
    val content: Color,
)

@Composable
fun bubbleColors(sender: BubbleSender): BubbleColors =
    when (sender) {
        BubbleSender.COMPANION -> BubbleColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        BubbleSender.USER -> BubbleColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
    }

/** Her bubbles sit left in lavender; the user's sit right in mint. The small corner points at the speaker. */
fun bubbleShape(sender: BubbleSender) =
    when (sender) {
        BubbleSender.COMPANION -> RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
        BubbleSender.USER -> RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    }

/**
 * One chat bubble. [bubbleModifier] goes on the bubble itself (long-press, accessibility actions); [trailing] sits
 * right after it (the ⋮ menu on Maya's replies).
 */
@Composable
fun ChatBubble(
    text: String,
    sender: BubbleSender,
    modifier: Modifier = Modifier,
    bubbleModifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = bubbleColors(sender)
    Box(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = if (sender == BubbleSender.USER) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Surface(
                color = colors.container,
                contentColor = colors.content,
                shape = bubbleShape(sender),
                modifier = Modifier.widthIn(max = 300.dp).then(bubbleModifier),
            ) {
                Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
            }
            trailing?.invoke()
        }
    }
}

@Preview(name = "Bubbles light")
@Composable
private fun BubblesLightPreview() =
    CompanionTheme(darkTheme = false) {
        Surface {
            Column(Modifier.padding(12.dp)) {
                ChatBubble("Hi! Want me to set a reminder?", BubbleSender.COMPANION)
                ChatBubble("Yes, 7pm please", BubbleSender.USER)
            }
        }
    }

@Preview(name = "Bubbles dark")
@Composable
private fun BubblesDarkPreview() =
    CompanionTheme(darkTheme = true) {
        Surface {
            Column(Modifier.padding(12.dp)) {
                ChatBubble("Hi! Want me to set a reminder?", BubbleSender.COMPANION)
                ChatBubble("Yes, 7pm please", BubbleSender.USER)
            }
        }
    }
