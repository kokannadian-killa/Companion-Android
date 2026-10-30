package com.kokannadian.companion.app.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.app.companion.CompanionNameWithAiLabel

/**
 * The chat header: the companion's name with the R1 "AI companion · not a human" label under it, then [actions]
 * (trial chip, Settings). When the width left at the current font scale is small (e.g. 320dp at a large font size),
 * the actions move to their own line so the name and label keep the full width; the label wraps, never truncates.
 */
@Composable
fun ChatHeader(
    name: String,
    modifier: Modifier = Modifier,
    onLabelLayout: (TextLayoutResult) -> Unit = {},
    onNameLayout: (TextLayoutResult) -> Unit = {},
    actions: @Composable RowScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = maxWidth / LocalDensity.current.fontScale < COMPACT_WIDTH
        if (compact) {
            Column(Modifier.fillMaxWidth()) {
                CompanionNameWithAiLabel(name, Modifier.fillMaxWidth(), onLabelLayout, onNameLayout)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CompanionNameWithAiLabel(name, Modifier.weight(1f), onLabelLayout, onNameLayout)
                actions()
            }
        }
    }
}

/** Below this width (in font-scaled dp) the header actions go on their own line. */
private val COMPACT_WIDTH = 300.dp
