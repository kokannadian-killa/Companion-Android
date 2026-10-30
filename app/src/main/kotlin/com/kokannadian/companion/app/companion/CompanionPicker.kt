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
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.actions.R as ActionsR

/**
 * The four companion cards (onboarding's first page and Settings). One radio group: TalkBack reads each card as
 * "name. vibe", a radio button, and "Selected" / "Not selected". [backend] picks the vibe line ([PlaceholderCopy.vibe]):
 * a test build without the native chat model notes that the personality comes with the model.
 */
@Composable
fun CompanionPicker(
    selectedId: String,
    names: Map<String, String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    roster: List<CompanionProfile> = CompanionRoster.all,
    backend: ChatBackendKind = ChatBuild.backendKind,
) {
    Column(modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        roster.forEach { profile ->
            val vibe = PlaceholderCopy.vibe(profile.vibe, backend)
            CompanionCard(profile, names[profile.id] ?: profile.defaultName, vibe, profile.id == selectedId) { onSelect(profile.id) }
        }
    }
}

@Composable
private fun CompanionCard(
    profile: CompanionProfile,
    name: String,
    vibe: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val state = stringResource(if (selected) R.string.companion_selected else R.string.companion_not_selected)
    val label = stringResource(R.string.companion_card_label, name, vibe)
    OutlinedCard(
        Modifier
            .fillMaxWidth()
            .testTag("companion-${profile.id}")
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = state
            },
        border =
            BorderStroke(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Stand-in art until Art ships a set per companion (decorative: the card's label carries the meaning).
            Image(painterResource(standInAvatar(profile)), contentDescription = null, Modifier.size(56.dp).clip(CircleShape))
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
            RadioButton(selected = selected, onClick = null)
        }
    }
}

/** A small static face per avatar set. Every set falls back to Maya's until Art adds theirs ([AvatarSets.BUNDLED]). */
@DrawableRes
internal fun standInAvatar(profile: CompanionProfile): Int =
    // Only Maya's set exists today, so avatarSetFor() is always AvatarSets.MAYA; Art adds a branch per new set.
    if (CompanionRoster.avatarSetFor(profile) ==
        AvatarSets.MAYA
    ) {
        ActionsR.drawable.ic_notification_large_face
    } else {
        ActionsR.drawable.ic_notification_large_face
    }
