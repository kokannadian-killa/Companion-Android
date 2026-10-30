package com.kokannadian.companion.app.companion

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.actions.R as ActionsR

/**
 * The selectable companion cards (onboarding's first page and Settings): [CompanionRoster.selectable], so companions
 * without their own art never appear (roster gate; Maya only today). One radio group: TalkBack reads each card as
 * "name. vibe", a radio button, and "Selected" / "Not selected". With a single companion there is nothing to choose,
 * so the card shows without a radio button or click action. [backend] picks the vibe line ([PlaceholderCopy.vibe]):
 * a test build without the native chat model notes that the personality comes with the model.
 */
@Composable
fun CompanionPicker(
    selectedId: String,
    names: Map<String, String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    roster: List<CompanionProfile> = CompanionRoster.selectable,
    backend: ChatBackendKind = ChatBuild.backendKind,
) {
    val shown = roster.filter(CompanionRoster::isSelectable) // never an art-less companion, whatever the caller passes
    val choice = shown.size > 1
    Column(if (choice) modifier.selectableGroup() else modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { profile ->
            val vibe = PlaceholderCopy.vibe(profile.vibe, backend)
            CompanionCard(profile, names[profile.id] ?: profile.defaultName, vibe, profile.id == selectedId, choice) {
                onSelect(profile.id)
            }
        }
    }
}

@Composable
private fun CompanionCard(
    profile: CompanionProfile,
    name: String,
    vibe: String,
    selected: Boolean,
    choice: Boolean,
    onClick: () -> Unit,
) {
    val state = stringResource(if (selected) R.string.companion_selected else R.string.companion_not_selected)
    val label = stringResource(R.string.companion_card_label, name, vibe)
    val base = Modifier.fillMaxWidth().testTag("companion-${profile.id}")
    OutlinedCard(
        (if (choice) base.selectable(selected = selected, role = Role.RadioButton, onClick = onClick) else base)
            .semantics {
                contentDescription = label
                if (choice) stateDescription = state
            },
        border =
            BorderStroke(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // The companion's own face (decorative: the card's label carries the meaning). Gated companions have none.
            companionFace(profile)?.let {
                Image(painterResource(it), contentDescription = null, Modifier.size(56.dp).clip(CircleShape))
            }
            Column(Modifier.weight(1f)) {
                // The card's contentDescription already reads "name. vibe"; keep TalkBack from reading it twice.
                Text(name, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
                Text(
                    vibe,
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (choice) RadioButton(selected = selected, onClick = null)
        }
    }
}

/**
 * Each art-bearing companion's own small face, keyed by companion id. Only Maya's ships; a gated companion (no own
 * art) has none, so nothing can draw Maya's face under another name. Art adds an entry when it flips [CompanionProfile.hasOwnArt].
 */
internal val COMPANION_FACES: Map<String, Int> = mapOf(CompanionRoster.MAYA to ActionsR.drawable.ic_notification_large_face)

/** [profile]'s own face, or null if it has no art of its own. */
@DrawableRes
internal fun companionFace(profile: CompanionProfile): Int? = COMPANION_FACES[profile.id]?.takeIf { profile.hasOwnArt }
