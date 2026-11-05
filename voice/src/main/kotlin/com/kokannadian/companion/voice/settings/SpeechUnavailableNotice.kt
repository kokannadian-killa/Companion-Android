package com.kokannadian.companion.voice.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kokannadian.companion.voice.SpeechOutputCopy
import com.kokannadian.companion.voice.SpeechOutputUnavailable
import com.kokannadian.companion.voice.VoiceSetupPrompt
import com.kokannadian.companion.voice.VoiceSetupTarget
import com.kokannadian.companion.voice.android.openVoiceSetup

/**
 * "Voice isn't available on this phone yet. Replies will show as text." with why, and **Set up voice**. That button
 * only opens a confirm dialog ([choice] non-null); the phone's speech settings or Google Play open only after **Open**
 * ([onConfirm] returns the target). [onDismiss] adds an OK button (chat, push-to-talk).
 */
@Composable
fun SpeechUnavailableNotice(
    reason: SpeechOutputUnavailable,
    choice: VoiceSetupTarget?,
    onRequestSetup: () -> Unit,
    onChoose: (VoiceSetupTarget) -> Unit,
    onConfirm: () -> VoiceSetupTarget?,
    onDismissSetup: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = SpeechOutputCopy.MESSAGE,
    onDismiss: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var openFailed by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
        Text(
            if (openFailed) SpeechOutputCopy.OPEN_FAILED else SpeechOutputCopy.detail(reason),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onRequestSetup,
                modifier = Modifier.semantics { contentDescription = SpeechOutputCopy.ACTION_LABEL },
            ) { Text(SpeechOutputCopy.ACTION) }
            onDismiss?.let { TextButton(onClick = it) { Text(SpeechOutputCopy.DISMISS) } }
        }
    }
    if (choice != null) {
        AlertDialog(
            onDismissRequest = onDismissSetup,
            title = { Text(SpeechOutputCopy.DIALOG_TITLE) },
            text = {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(SpeechOutputCopy.DIALOG_BODY, style = MaterialTheme.typography.bodyMedium)
                    SetupOption(SpeechOutputCopy.OPTION_SETTINGS, choice == VoiceSetupTarget.SPEECH_SETTINGS) {
                        onChoose(VoiceSetupTarget.SPEECH_SETTINGS)
                    }
                    SetupOption(SpeechOutputCopy.OPTION_PLAY, choice == VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY) {
                        onChoose(VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onConfirm()?.let { openFailed = !openVoiceSetup(context, it) } }) {
                    Text(SpeechOutputCopy.CONFIRM)
                }
            },
            dismissButton = { TextButton(onClick = onDismissSetup) { Text(SpeechOutputCopy.CANCEL) } },
        )
    }
}

/** [SpeechUnavailableNotice] with its own [VoiceSetupPrompt], for screens without a settings holder. */
@Composable
fun SpeechUnavailableNotice(
    reason: SpeechOutputUnavailable,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val prompt = remember { VoiceSetupPrompt() }
    val choice by prompt.choice.collectAsState()
    SpeechUnavailableNotice(
        reason = reason,
        choice = choice,
        onRequestSetup = { prompt.request(reason) },
        onChoose = prompt::choose,
        onConfirm = prompt::confirm,
        onDismissSetup = prompt::dismiss,
        modifier = modifier,
        onDismiss = onDismiss,
    )
}

@Composable
private fun SetupOption(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Runs [action] every time the screen resumes (e.g. back from the phone's speech settings or Google Play). */
@Composable
fun OnResume(action: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(action)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) latest() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
