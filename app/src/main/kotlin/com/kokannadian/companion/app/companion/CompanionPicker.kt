package com.kokannadian.companion.app.companion

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.disabled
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
 * Whether companions that can't be picked yet (no art of their own: [CompanionRoster.isSelectable] false) show as
 * visible "coming soon" cards (Companion Lead for Ko, 2026-11-21). One switch, so the open KO-DECISIONS P19 (hide them)
 * and P3 (their names are placeholders) can turn it off without touching the picker.
 */
const val SHOW_COMING_SOON = true

/**
 * The companion cards (onboarding's choose page and Settings › Companion). Each card shows the companion's face, name
 * and vibe line ([companionVibe], in the phone's language). Companions that can be picked come first; with more than
 * one they form a radio group ("name. vibe", radio button, "Selected" / "Not selected"); with one, its card has no radio
 * button or click action (nothing to choose). After them, when [showComingSoon], the others show as "coming soon"
 * cards: visible but never pickable, whatever the caller passes (no click action, disabled, not in the radio group, a
 * stand-in initial instead of a face, so nothing draws Maya's face under another name). TalkBack reads them as
 * "name. vibe" and "Coming soon. Can't be picked yet.", after the cards that can be picked. [backend] picks the vibe
 * line ([PlaceholderCopy.vibe]): a test build without the native chat model notes the personality comes with the model.
 */
@Composable
fun CompanionPicker(
    selectedId: String,
    names: Map<String, String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    roster: List<CompanionProfile> = CompanionRoster.all,
    backend: ChatBackendKind = ChatBuild.backendKind,
    showComingSoon: Boolean = SHOW_COMING_SOON,
) {
    val pickable = roster.filter(CompanionRoster::isSelectable)
    val comingSoon = if (showComingSoon) roster.filterNot(CompanionRoster::isSelectable) else emptyList()
    val choice = pickable.size > 1
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(if (choice) Modifier.selectableGroup() else Modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pickable.forEach { profile ->
                val vibe = PlaceholderCopy.vibe(companionVibe(profile), backend)
                CompanionCard(profile, names[profile.id] ?: profile.defaultName, vibe, profile.id == selectedId, choice) {
                    onSelect(profile.id)
                }
            }
        }
        comingSoon.forEach { profile ->
            ComingSoonCard(profile, names[profile.id] ?: profile.defaultName, PlaceholderCopy.vibe(companionVibe(profile), backend))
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
            // The companion's own face (decorative: the card's label carries the meaning).
            companionFace(profile)?.let {
                Image(painterResource(it), contentDescription = null, Modifier.size(56.dp).clip(CircleShape))
            } ?: InitialFace(name)
            CardText(name, vibe, Modifier.weight(1f))
            if (choice) RadioButton(selected = selected, onClick = null)
        }
    }
}

/** A companion that can't be picked yet: shown, never clickable, announced as coming soon and disabled. */
@Composable
private fun ComingSoonCard(
    profile: CompanionProfile,
    name: String,
    vibe: String,
) {
    val label = stringResource(R.string.companion_card_label, name, vibe)
    val state = stringResource(R.string.companion_coming_soon_state)
    OutlinedCard(
        Modifier
            .fillMaxWidth()
            .testTag("companion-${profile.id}")
            .semantics {
                contentDescription = label
                stateDescription = state
                disabled()
            },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InitialFace(name) // no art of its own yet: never another companion's face
            CardText(name, vibe, Modifier.weight(1f))
            Box(Modifier.testTag("coming-soon-${profile.id}")) {
                Text(
                    stringResource(R.string.companion_coming_soon),
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CardText(
    name: String,
    vibe: String,
    modifier: Modifier,
) {
    Column(modifier) {
        // The card's contentDescription already reads "name. vibe"; keep TalkBack from reading it twice.
        Text(name, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
        Text(
            vibe,
            Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A plain circle with the name's first letter, for a companion with no face of its own (decorative). */
@Composable
private fun InitialFace(name: String) {
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).uppercase(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The vibe line in the phone's language: the app's string for this companion, or the roster's English line. */
@Composable
private fun companionVibe(profile: CompanionProfile): String = COMPANION_VIBES[profile.id]?.let { stringResource(it) } ?: profile.vibe

/** Each companion's picker vibe line (values and values-fr); English matches [CompanionProfile.vibe] (a test checks). */
internal val COMPANION_VIBES: Map<String, Int> =
    mapOf(
        CompanionRoster.MAYA to R.string.companion_vibe_maya,
        CompanionRoster.ADULT_WOMAN to R.string.companion_vibe_adult_woman,
        CompanionRoster.YOUNG_MAN to R.string.companion_vibe_young_man,
        CompanionRoster.ADULT_MAN to R.string.companion_vibe_adult_man,
    )

/**
 * Each art-bearing companion's own small face, keyed by companion id. Only Maya's ships; a gated companion (no own
 * art) has none (its coming-soon card shows an initial), so nothing can draw Maya's face under another name. Art adds
 * an entry when it flips [CompanionProfile.hasOwnArt].
 */
internal val COMPANION_FACES: Map<String, Int> = mapOf(CompanionRoster.MAYA to ActionsR.drawable.ic_notification_large_face)

/** [profile]'s own face, or null if it has no art of its own. */
@DrawableRes
internal fun companionFace(profile: CompanionProfile): Int? = COMPANION_FACES[profile.id]?.takeIf { profile.hasOwnArt }
