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
 * "I'm an AI" disclosure (research §3), kept simple in the roster PR:
 *  - once in onboarding: OnboardingPage.AI_NOTICE on the Hello page;
 *  - persistently: [AiLabel] in the chat header, and R.string.companion_ai_notice in Settings > Companion.
 * Extension point for feature/safety-compliance (docs/STORE.md §6.3): the session-start / periodic banner, crisis card
 * and age screen belong there, not here. Reuse R.string.companion_ai_notice / companion_ai_label so the wording stays
 * in one place.
 */

/** The persistent, unobtrusive "AI" label next to the companion's name (research §3 disclosure). */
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
