package com.kokannadian.companion.voice.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** Where the settings screen's voice section stands while the [VoiceController] is being built. */
sealed interface VoiceSettingsLoad<out T> {
    data object Loading : VoiceSettingsLoad<Nothing>

    data class Ready<T>(
        val value: T,
    ) : VoiceSettingsLoad<T>

    /** Building the controller threw or took longer than [VoiceSettingsLoader.TIMEOUT_MS]; the UI offers Retry. */
    data object Failed : VoiceSettingsLoad<Nothing>
}

/**
 * Makes sure "Loading voice settings…" always resolves to a real state. `VoiceFactory.create` already gives up on
 * the system TTS engine after 5 s (and then shows the no-TTS text), and nothing here touches the network or needs
 * Piper voice files, but a throwing engine or a stuck binder would otherwise leave the spinner text up forever (or
 * crash the screen). This bounds the whole build and turns errors into [VoiceSettingsLoad.Failed].
 */
object VoiceSettingsLoader {
    /** Longer than AndroidTtsEngine's 5 s init timeout, so a slow-but-working engine still loads normally. */
    const val TIMEOUT_MS = 8_000L

    const val LOADING = "Loading voice settings…"
    const val FAILED = "Voice settings didn't load. Replies are shown as text for now."
    const val RETRY = "Retry"

    suspend fun <T> load(
        timeoutMs: Long = TIMEOUT_MS,
        create: suspend () -> T,
    ): VoiceSettingsLoad<T> =
        try {
            withTimeoutOrNull(timeoutMs) { create() }?.let { VoiceSettingsLoad.Ready(it) } ?: VoiceSettingsLoad.Failed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            VoiceSettingsLoad.Failed
        }
}

/**
 * Builds the controller with [create] (bounded by [VoiceSettingsLoader]), shows [content] once it's ready, an error
 * with Retry if it failed, and closes the controller when this leaves the composition.
 */
@Composable
fun VoiceSettingsLoaderSection(
    create: suspend () -> VoiceController,
    content: @Composable (VoiceController) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    var load by remember { mutableStateOf<VoiceSettingsLoad<VoiceController>>(VoiceSettingsLoad.Loading) }
    LaunchedEffect(attempt) {
        load = VoiceSettingsLoad.Loading
        load = VoiceSettingsLoader.load(create = create)
    }
    val ready = (load as? VoiceSettingsLoad.Ready)?.value
    DisposableEffect(ready) { onDispose { ready?.close() } }
    when (val l = load) {
        is VoiceSettingsLoad.Ready -> content(l.value)
        VoiceSettingsLoad.Loading -> Text(VoiceSettingsLoader.LOADING, style = MaterialTheme.typography.bodyMedium)
        VoiceSettingsLoad.Failed ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(VoiceSettingsLoader.FAILED, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { attempt++ }) { Text(VoiceSettingsLoader.RETRY) }
            }
    }
}
