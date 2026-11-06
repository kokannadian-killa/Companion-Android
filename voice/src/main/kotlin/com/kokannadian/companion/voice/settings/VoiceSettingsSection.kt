package com.kokannadian.companion.voice.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.kokannadian.companion.voice.SpeechOutputCopy
import com.kokannadian.companion.voice.SpeechOutputUnavailable
import com.kokannadian.companion.voice.TtsVoice
import com.kokannadian.companion.voice.VoiceSettings
import com.kokannadian.companion.voice.VoiceSetupTarget
import com.kokannadian.companion.voice.android.PiperTtsEngine
import com.kokannadian.companion.voice.android.VoiceFactory
import java.util.Locale

/**
 * Voice settings section: speak replies, system voice, rate and pitch with a preview, the mic permission
 * explainer, and the "Allow online speech recognition" opt-in. Drop it into any settings screen; it handles the permission prompt and the App-settings link.
 */
@Composable
fun VoiceSettingsSection(
    state: VoiceSettingsStateHolder,
    modifier: Modifier = Modifier,
) {
    val ui by state.uiState.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val rationale = {
        activity?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, VoiceFactory.MIC_PERMISSION) } ?: false
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            state.onMicPermissionResult(granted, rationale())
        }
    val appSettingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            state.refreshMicPermission(rationale())
        }
    LaunchedEffect(Unit) { state.refreshMicPermission(rationale()) }
    OnResume(state::refreshSpeechOutput) // back from the phone's speech settings or Google Play: voice turns on
    val piperSupported = remember { PiperTtsEngine.isSupportedDevice() }

    VoiceSettingsContent(
        ui = ui,
        modifier = modifier,
        onSpeakReplies = state::setSpeakReplies,
        onSelectVoice = state::selectVoice,
        onRate = state::setSpeechRate,
        onPitch = state::setPitch,
        onPreview = state::togglePreview,
        onPlayAll = state::togglePlayAllCompanionVoices,
        voiceSetup =
            VoiceSetupActions(
                onRequest = state::requestVoiceSetup,
                onChoose = state::chooseVoiceSetup,
                onConfirm = state::confirmVoiceSetup,
                onDismiss = state::dismissVoiceSetup,
            ),
        onRequestMic = {
            state.onMicPermissionRequested()
            permissionLauncher.launch(VoiceFactory.MIC_PERMISSION)
        },
        onOpenAppSettings = { appSettingsLauncher.launch(appSettingsIntent(context)) },
        onAllowOnlineRecognition = state::setAllowOnlineRecognition,
        piperSupported = piperSupported,
        piperActions =
            PiperActions(
                onEngine = state::setEngine,
                onSelectVoice = state::selectPiperVoice,
                onFollowCompanion = state::followCompanionVoice,
                onRequestDownload = state::requestPiperDownload,
                onApproveDownload = state::approvePendingDownload,
                onDismissDownload = state::dismissPendingDownload,
                onCancelDownload = state::cancelPiperDownload,
                onRequestRemoval = state::requestPiperRemoval,
                onConfirmRemoval = state::confirmPendingRemoval,
                onDismissRemoval = state::dismissPendingRemoval,
                onRequestClearPartial = state::requestClearPartial,
                onConfirmClearPartial = state::confirmPendingPartialClear,
                onDismissClearPartial = state::dismissPendingPartialClear,
            ),
    )
}

/** Stateless body of [VoiceSettingsSection], for previews and screenshot tests. */
@Composable
fun VoiceSettingsContent(
    ui: VoiceSettingsUiState,
    onSpeakReplies: (Boolean) -> Unit,
    onSelectVoice: (String?) -> Unit,
    onRate: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onPreview: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onAllowOnlineRecognition: (Boolean) -> Unit = {},
    piperSupported: Boolean = false,
    piperActions: PiperActions = PiperActions(),
    onPlayAll: () -> Unit = {},
    voiceSetup: VoiceSetupActions = VoiceSetupActions(),
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Voice", style = MaterialTheme.typography.titleMedium)
        val unavailable = ui.speechUnavailable
        if (unavailable != null || !ui.canSpeak) {
            SpeechUnavailableNotice(
                reason = unavailable ?: SpeechOutputUnavailable.INIT_FAILED,
                choice = ui.voiceSetup,
                onRequestSetup = voiceSetup.onRequest,
                onChoose = voiceSetup.onChoose,
                onConfirm = voiceSetup.onConfirm,
                onDismissSetup = voiceSetup.onDismiss,
                message = VoiceSettingsCopy.NO_TTS,
            )
            if (ui.playAllAvailable) PlayAllCompanionsRow(ui, onPlayAll) // debug builds only: says why it can't play
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Speak replies", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        VoiceSettingsCopy.SPEAK_REPLIES_SUMMARY,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = ui.settings.speakReplies, onCheckedChange = onSpeakReplies)
            }
            if (ui.piperVoices.isNotEmpty()) EngineChoice(ui, piperSupported, piperActions)
            VoicePicker(ui.voices, ui.selectedVoice, onSelectVoice)
            SettingSlider("Speed", ui.settings.speechRate, VoiceSettings.MIN_RATE..VoiceSettings.MAX_RATE, onRate)
            SettingSlider("Pitch", ui.settings.pitch, VoiceSettings.MIN_PITCH..VoiceSettings.MAX_PITCH, onPitch)
            OutlinedButton(onClick = onPreview) { Text(if (ui.previewing) "Stop preview" else "Preview voice") }
            if (ui.playAllAvailable) PlayAllCompanionsRow(ui, onPlayAll) // debug builds only
        }
        if (ui.canListen) {
            MicPermissionCard(ui.mic, onRequestMic, onOpenAppSettings)
            OnlineRecognitionRow(ui.settings.allowOnlineRecognition, onAllowOnlineRecognition)
        }
        ui.micUnavailableReason?.let { reason ->
            Text(
                reason.userMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnlineRecognitionRow(
    allowed: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Allow online speech recognition", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (allowed) ONLINE_RECOGNITION_DISCLOSURE else "Off: speech is turned into text only on your phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = allowed, onCheckedChange = onChange)
    }
}

/**
 * Voice settings copy that describes how the mic works, kept here so VoiceSettingsCopyTest can check it against the
 * real flows: the chat's Mic button is tap **Mic** to start, tap **Done** to finish (`ChatScreen.MicButton`); the
 * push-to-talk screen opened by a long-press on the home-screen companion is hold to talk, let go to send
 * (`PushToTalkActivity`). Neutral wording: no pronoun for the companion (any companion can be active).
 */
object VoiceSettingsCopy {
    /** No working speech engine (any [SpeechOutputUnavailable] reason): [SpeechOutputCopy.MESSAGE]. */
    const val NO_TTS = SpeechOutputCopy.MESSAGE
    const val SPEAK_REPLIES_SUMMARY = "Read chat replies aloud."
    const val MIC_INTRO =
        "In chat, tap Mic to talk instead of typing, then tap Done when you've finished. " +
            "On the push-to-talk screen (long-press your companion on the home screen), hold the button while you talk " +
            "and let go to send. The mic is only on while it's listening, " +
            "speech is turned into text on your phone unless you allow online recognition below, " +
            "and we never record or upload your voice."
}

/** Shown next to the switch once it is on. */
const val ONLINE_RECOGNITION_DISCLOSURE = "Audio may be sent to your phone's speech provider (e.g. Google) to turn it into text."

@Composable
private fun VoicePicker(
    voices: List<TtsVoice>,
    selected: TtsVoice?,
    onSelect: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column {
        Text("Voice", style = MaterialTheme.typography.bodyLarge)
        Box {
            OutlinedButton(onClick = { open = true }, enabled = voices.isNotEmpty()) {
                Text(selected?.label ?: DEFAULT_VOICE_LABEL)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text(DEFAULT_VOICE_LABEL) }, onClick = {
                    open = false
                    onSelect(null)
                })
                voices.forEach { v ->
                    DropdownMenuItem(text = { Text(v.label) }, onClick = {
                        open = false
                        onSelect(v.name)
                    })
                }
            }
        }
        if (voices.isEmpty()) {
            Text(
                "Only the system default voice is installed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Keeps the drag local and saves once on release, so DataStore isn't written every frame. */
@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onCommit: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var local by remember { mutableFloatStateOf(value) }
    val shown = if (dragging) local else value
    Column {
        Text("$label: ${String.format(Locale.US, "%.2f", shown)}x", style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = shown,
            onValueChange = {
                dragging = true
                local = it
            },
            onValueChangeFinished = {
                dragging = false
                onCommit(local)
            },
            valueRange = range,
            steps = 14,
        )
    }
}

@Composable
private fun MicPermissionCard(
    status: MicPermissionStatus,
    onRequest: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Microphone", style = MaterialTheme.typography.titleSmall)
            Text(
                VoiceSettingsCopy.MIC_INTRO,
                style = MaterialTheme.typography.bodyMedium,
            )
            when (status) {
                MicPermissionStatus.GRANTED ->
                    Text("Microphone allowed.", style = MaterialTheme.typography.bodySmall)
                MicPermissionStatus.CAN_REQUEST ->
                    Button(onClick = onRequest) { Text("Allow microphone") }
                MicPermissionStatus.PERMANENTLY_DENIED -> {
                    Text(
                        "The microphone is turned off for this app. You can switch it on in App settings > Permissions.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onOpenAppSettings) { Text("Open app settings") }
                }
            }
        }
    }
}

private const val DEFAULT_VOICE_LABEL = "System default"

internal fun appSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Preview(showBackground = true)
@Composable
private fun VoiceSettingsPreview() {
    VoiceSettingsContent(
        ui =
            VoiceSettingsUiState(
                voices = listOf(TtsVoice("en-us-x-tpf-local", "English (United States) · en-us-x-tpf-local", "en-US")),
                canSpeak = true,
                canListen = true,
                mic = MicPermissionStatus.PERMANENTLY_DENIED,
            ),
        onSpeakReplies = {},
        onSelectVoice = {},
        onRate = {},
        onPitch = {},
        onPreview = {},
        onRequestMic = {},
        onOpenAppSettings = {},
    )
}

/** Copy of the debug-only "Play all companion voices" row (not translated: it never ships in release). */
internal object PlayAllCopy {
    const val TITLE = "Play all companion voices"
    const val SUBTITLE = "Debug build only. Plays the preview line as Maya, Juno, Kai and Rowan, each in their own voice."
    const val PLAY = "Play all"
    const val STOP = "Stop"
    const val STARTING = "Starting…"

    /**
     * The status line: the no-voice message when the phone can't speak; "Now playing: Kai (John)" /
     * "Now playing: Kai (system voice)" while it runs; else null.
     */
    fun status(ui: VoiceSettingsUiState): String? =
        when {
            ui.speechUnavailable != null -> SpeechOutputCopy.MESSAGE
            !ui.playingAll -> null
            ui.nowPlaying != null -> "Now playing: ${ui.nowPlaying.label}"
            else -> STARTING
        }
}

@Composable
private fun PlayAllCompanionsRow(
    ui: VoiceSettingsUiState,
    onPlayAll: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(PlayAllCopy.TITLE, style = MaterialTheme.typography.bodyLarge)
            Text(
                PlayAllCopy.status(ui) ?: PlayAllCopy.SUBTITLE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onPlayAll, enabled = ui.speechUnavailable == null) {
            Text(if (ui.playingAll) PlayAllCopy.STOP else PlayAllCopy.PLAY)
        }
    }
}

/** "Set up voice" callbacks for [VoiceSettingsContent] (the holder's confirm step: [VoiceSettingsStateHolder.requestVoiceSetup]). */
data class VoiceSetupActions(
    val onRequest: () -> Unit = {},
    val onChoose: (VoiceSetupTarget) -> Unit = {},
    val onConfirm: () -> VoiceSetupTarget? = { null },
    val onDismiss: () -> Unit = {},
)
