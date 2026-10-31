package com.kokannadian.companion.voice.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.voice.TtsEngineChoice
import com.kokannadian.companion.voice.piper.DownloadRequest
import com.kokannadian.companion.voice.piper.PartialClearRequest
import com.kokannadian.companion.voice.piper.PiperInstallState
import com.kokannadian.companion.voice.piper.RemovalRequest
import java.util.Locale

/** Callbacks for the Piper part of Voice settings. Defaults do nothing (previews, hosts without Piper). */
data class PiperActions(
    val onEngine: (TtsEngineChoice) -> Unit = {},
    val onSelectVoice: (String) -> Unit = {},
    val onFollowCompanion: () -> Unit = {},
    val onRequestDownload: (String) -> Unit = {},
    val onApproveDownload: () -> Unit = {},
    val onDismissDownload: () -> Unit = {},
    val onCancelDownload: (String) -> Unit = {},
    val onRequestRemoval: (String) -> Unit = {},
    val onConfirmRemoval: () -> Unit = {},
    val onDismissRemoval: () -> Unit = {},
    val onRequestClearPartial: (String) -> Unit = {},
    val onConfirmClearPartial: () -> Unit = {},
    val onDismissClearPartial: () -> Unit = {},
)

/** Marks the active companion's own voice in the list. */
internal const val COMPANION_VOICE_TAG = "Your companion's voice"

/** Why the system voice is speaking although the Piper engine is chosen. */
internal fun piperFallbackNote(ui: VoiceSettingsUiState): String =
    if (ui.followsCompanion) {
        val name = ui.companionPiperVoice?.displayName
        if (name != null) {
            "Using the system voice until your companion's voice ($name) is downloaded."
        } else {
            "Using the system voice: your companion's voice isn't available to download yet."
        }
    } else {
        "Using the system voice until you download and pick a Piper voice."
    }

/** Subtitle of the "Match my companion" row. */
internal fun matchCompanionSubtitle(ui: VoiceSettingsUiState): String {
    val name = ui.companionPiperVoice?.displayName ?: return "Each companion speaks with their own voice once it's downloaded."
    return "Each companion speaks with their own voice once it's downloaded. This one uses $name."
}

internal fun formatMb(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / 1_000_000.0)

@Composable
internal fun EngineChoice(
    ui: VoiceSettingsUiState,
    supported: Boolean,
    actions: PiperActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Speech engine", style = MaterialTheme.typography.bodyLarge)
        EngineRow("System voice", "Your phone's text-to-speech. Nothing to download.", ui.settings.engine == TtsEngineChoice.SYSTEM) {
            actions.onEngine(TtsEngineChoice.SYSTEM)
        }
        EngineRow(
            "Piper voice",
            if (supported) {
                "The same natural voice on every phone, run on your phone. Needs a one-time download."
            } else {
                "Not available on this phone."
            },
            ui.settings.engine == TtsEngineChoice.PIPER,
            enabled = supported,
        ) { actions.onEngine(TtsEngineChoice.PIPER) }
        if (ui.settings.engine == TtsEngineChoice.PIPER && supported) {
            if (ui.activePiperVoice == null) {
                Text(
                    piperFallbackNote(ui),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (ui.companionPiperVoiceId != null && ui.piperVoices.isNotEmpty()) {
                EngineRow(
                    "Match my companion",
                    matchCompanionSubtitle(ui),
                    ui.followsCompanion,
                ) { actions.onFollowCompanion() }
            }
            PiperVoiceList(ui, actions)
        }
    }
    ui.pendingDownload?.let { DownloadApprovalDialog(it, actions) }
    ui.pendingRemoval?.let { RemovalDialog(it, actions) }
    ui.pendingPartialClear?.let { ClearPartialDialog(it, actions) }
}

@Composable
private fun EngineRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PiperVoiceList(
    ui: VoiceSettingsUiState,
    actions: PiperActions,
) {
    if (ui.piperVoices.isEmpty()) {
        Text("No Piper voices are available yet.", style = MaterialTheme.typography.bodySmall)
        return
    }
    ui.piperVoices.forEach { row ->
        val v = row.voice
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row.state == PiperInstallState.Installed) {
                        RadioButton(
                            selected = !ui.followsCompanion && ui.settings.piperVoiceId == v.id,
                            onClick = { actions.onSelectVoice(v.id) },
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(v.displayName, style = MaterialTheme.typography.bodyLarge)
                        Text("${v.description} · ${formatMb(v.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                        if (v.id == ui.companionPiperVoiceId) {
                            Text(COMPANION_VOICE_TAG, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                when (val s = row.state) {
                    is PiperInstallState.NotInstalled ->
                        Column {
                            OutlinedButton(onClick = { actions.onRequestDownload(v.id) }) {
                                Text(if (s.partialBytes > 0) "Resume download" else "Download")
                            }
                            ClearPartialButton(row, actions)
                        }
                    is PiperInstallState.Downloading -> {
                        LinearProgressIndicator(progress = { s.fraction }, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${formatMb(s.bytes)} of ${formatMb(s.totalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { actions.onCancelDownload(v.id) }) { Text("Cancel") }
                        }
                    }
                    PiperInstallState.Installed ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Installed", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { actions.onRequestRemoval(v.id) }) { Text("Remove") }
                        }
                    is PiperInstallState.Failed -> {
                        Text(
                            "Download failed: ${s.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Column {
                            OutlinedButton(onClick = { actions.onRequestDownload(v.id) }) { Text("Try again") }
                            ClearPartialButton(row, actions)
                        }
                    }
                }
            }
        }
    }
}

/** "Clear partial download (X MB)" whenever an unfinished download left files for this voice. */
@Composable
private fun ClearPartialButton(
    row: PiperVoiceRow,
    actions: PiperActions,
) {
    if (!row.canClearPartial) return
    TextButton(onClick = { actions.onRequestClearPartial(row.voice.id) }) {
        Text(clearPartialLabel(row.partialBytes))
    }
}

internal fun clearPartialLabel(bytes: Long): String = "Clear partial download (${formatMb(bytes)})"

@Composable
private fun ClearPartialDialog(
    request: PartialClearRequest,
    actions: PiperActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismissClearPartial,
        title = { Text("Clear partial download?") },
        text = {
            Text(
                "This deletes the unfinished download of ${request.voice.displayName} (${formatMb(request.bytes)}) from " +
                    "your phone. Installed voices aren't touched. A new download starts from the beginning.",
            )
        },
        confirmButton = { TextButton(onClick = actions.onConfirmClearPartial) { Text("Clear") } },
        dismissButton = { TextButton(onClick = actions.onDismissClearPartial) { Text("Keep") } },
    )
}

/** Nothing is downloaded until the user taps "Download" here. */
@Composable
private fun DownloadApprovalDialog(
    request: DownloadRequest,
    actions: PiperActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismissDownload,
        title = { Text("Download ${request.voice.displayName}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Voice: ${request.voice.displayName} (${request.voice.id})")
                Text("Size: ${formatMb(request.totalBytes)}")
                Text("Source:")
                request.sourceUrls.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text("License:")
                request.licenses.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text(
                    "Only voice data is downloaded. Each file is checked against a fixed fingerprint (SHA-256) and deleted if it doesn't match.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = actions.onApproveDownload) { Text("Download") } },
        dismissButton = { TextButton(onClick = actions.onDismissDownload) { Text("Not now") } },
    )
}

@Composable
private fun RemovalDialog(
    request: RemovalRequest,
    actions: PiperActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismissRemoval,
        title = { Text("Remove ${request.voice.displayName}?") },
        text = {
            Text(
                "This deletes the downloaded voice (${formatMb(request.bytes)}) from your phone. Your other settings stay. " +
                    "You can download it again later.",
            )
        },
        confirmButton = { TextButton(onClick = actions.onConfirmRemoval) { Text("Remove") } },
        dismissButton = { TextButton(onClick = actions.onDismissRemoval) { Text("Keep") } },
    )
}
