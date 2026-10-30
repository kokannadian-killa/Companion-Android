package com.kokannadian.companion.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.app.companion.CompanionPicker
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.CompanionStyle
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Settings: who you're chatting with (the picker), the selected companion's own two style sliders (saved per
 * companion), the separate flirting opt-in and the AI notice. In a test build without the native chat model
 * ([ChatBackendKind.PLACEHOLDER]) the style and flirting lines say what they do there (`*_placeholder` strings).
 *
 * @param selectableCount how many companions can be picked ([CompanionRoster.selectable]); with one (roster gate:
 *   Maya only) the style text doesn't mention other companions' styles. The placeholder line never does.
 */
@Composable
fun CompanionSection(
    settings: CompanionSettings,
    selectableCount: Int = CompanionRoster.selectable.size,
    backend: ChatBackendKind = ChatBuild.backendKind,
) {
    val placeholder = backend == ChatBackendKind.PLACEHOLDER
    val scope = rememberCoroutineScope()
    val selected by settings.selectedCompanion.collectAsState(CompanionRoster.default)
    val names by settings.names.collectAsState(emptyMap())
    val style by settings.style.collectAsState(CompanionRoster.default.defaultStyle)
    val flirting by settings.flirting.collectAsState(false)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.companion_settings_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.companion_ai_notice, names[selected.id] ?: selected.defaultName),
            Modifier.testTag("ai-notice"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CompanionPicker(selected.id, names, onSelect = { id -> scope.launch { settings.selectCompanion(id) } }, backend = backend)
        val shownName = names[selected.id] ?: selected.defaultName
        Text(stringResource(R.string.companion_style_title), style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(
                when {
                    placeholder -> R.string.companion_style_for_placeholder
                    selectableCount > 1 -> R.string.companion_style_for
                    else -> R.string.companion_style_for_single
                },
                shownName,
            ),
            Modifier.testTag("style-for"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StyleSlider(
            start = stringResource(R.string.companion_style_chatty),
            end = stringResource(R.string.companion_style_concise),
            value = style.concise,
            tag = "style-concise",
        ) { v -> scope.launch { settings.updateStyle { it.copy(concise = v) } } }
        StyleSlider(
            start = stringResource(R.string.companion_style_playful),
            end = stringResource(R.string.companion_style_calm),
            value = style.calm,
            tag = "style-calm",
        ) { v -> scope.launch { settings.updateStyle { it.copy(calm = v) } } }
        Text(
            stringResource(if (placeholder) R.string.companion_style_hint_placeholder else R.string.companion_style_hint),
            Modifier.testTag("style-hint"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = { scope.launch { settings.resetStyle() } },
            enabled = style != selected.defaultStyle,
            modifier = Modifier.testTag("style-reset"),
        ) { Text(stringResource(R.string.companion_style_reset, shownName)) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.companion_flirting_title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(
                        if (placeholder) R.string.companion_flirting_subtitle_placeholder else R.string.companion_flirting_subtitle,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = flirting,
                onCheckedChange = { on -> scope.launch { settings.setFlirting(on) } },
                modifier = Modifier.testTag("flirting-toggle"),
            )
        }
    }
}

/** A 0..100 slider between two labelled ends; saves when the finger lifts (not on every frame). */
@Composable
private fun StyleSlider(
    start: String,
    end: String,
    value: Int,
    tag: String,
    onChange: (Int) -> Unit,
) {
    var local by remember { mutableFloatStateOf(value.toFloat()) }
    LaunchedEffect(value) { local = value.toFloat() }
    val label = stringResource(R.string.companion_style_slider_label, start, end)
    val state = stringResource(R.string.companion_style_slider_state, local.roundToInt())
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(start, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            Text(end, style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local.roundToInt()) },
            valueRange = CompanionStyle.RANGE.first.toFloat()..CompanionStyle.RANGE.last.toFloat(),
            modifier =
                Modifier.testTag(tag).semantics {
                    contentDescription = label
                    stateDescription = state
                },
        )
    }
}
