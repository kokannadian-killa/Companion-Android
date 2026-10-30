package com.kokannadian.companion.app.companion

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R

/*
 * "I'm an AI" disclosure (docs/STORE.md §6.3):
 *  - R1: [AiLabel] is always visible next to the companion's name in the chat header (the text matches
 *    ComplianceCopy.AI_LABEL; tests keep them equal);
 *  - R2/R3: the session-start / every-2h45m banner (app.safety.AiNoticeBanner, scheduled by ChatSession);
 *  - R5: the onboarding notice screen (app.safety.OnboardingNoticeScreen), plus R.string.companion_ai_notice in
 *    Settings > Companion.
 */

/** R1: the persistent "AI companion · not a human" label next to the companion's name; cannot be turned off. */
@Composable
fun AiLabel(
    name: String,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.companion_ai_label_description, name)
    Text(
        stringResource(R.string.companion_ai_label),
        modifier
            .testTag("ai-label")
            .clearAndSetSemantics { contentDescription = description }
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
