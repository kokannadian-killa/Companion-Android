package com.kokannadian.companion.app.chat

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.llm.ModelDownloadPrompt
import com.kokannadian.companion.chat.llm.ModelState

/**
 * The on-device model's setup card above the input: the size / Wi-Fi prompt (nothing downloads before "Download"),
 * progress, and failures. Nothing at all for [ModelState.Unavailable] (no native engine in this build) or Ready.
 */
@Composable
fun ModelSetupCard(
    state: ModelState,
    dismissed: Boolean,
    companionName: String,
    prompt: () -> ModelDownloadPrompt?,
    onDownload: (ModelDownloadPrompt) -> Unit,
    onRetryLoad: () -> Unit,
    onNotNow: () -> Unit,
) {
    val context = LocalContext.current
    val size = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
    when (state) {
        ModelState.Unavailable, ModelState.Ready -> return
        ModelState.NeedsDownload -> {
            if (dismissed) return
            val p = prompt() ?: return
            SetupCard {
                Text(stringResource(R.string.model_prompt_title, companionName), style = MaterialTheme.typography.titleSmall)
                PromptBody(p, size)
                PromptButtons(p, onDownload, onNotNow)
            }
        }
        is ModelState.Downloading ->
            SetupCard {
                val pct = if (state.total > 0) (state.bytes * 100 / state.total).toInt().coerceIn(0, 100) else 0
                Text(stringResource(R.string.model_downloading, pct, size(state.bytes), size(state.total)))
                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                if (state.attempt > 1) Text(stringResource(R.string.model_retrying, state.attempt, MAX_ATTEMPTS))
            }
        ModelState.Loading -> SetupCard { Text(stringResource(R.string.model_loading)) }
        is ModelState.Failed -> {
            if (dismissed) return
            SetupCard {
                Text(
                    stringResource(
                        when (state.reason) {
                            ModelState.Reason.DOWNLOAD -> R.string.model_failed_download
                            ModelState.Reason.CHECKSUM -> R.string.model_failed_checksum
                            ModelState.Reason.LOAD -> R.string.model_failed_load
                        },
                    ),
                )
                if (state.reason == ModelState.Reason.LOAD) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRetryLoad) { Text(stringResource(R.string.model_try_again)) }
                        OutlinedButton(onClick = onNotNow) { Text(stringResource(R.string.model_prompt_not_now)) }
                    }
                } else {
                    // Trying again shows the same size / Wi-Fi facts and needs a fresh tap.
                    prompt()?.let { p ->
                        PromptBody(p, size)
                        PromptButtons(p, onDownload, onNotNow, retry = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptBody(
    p: ModelDownloadPrompt,
    size: (Long) -> String,
) {
    Text(stringResource(R.string.model_prompt_body, size(p.spec.sizeBytes), p.spec.displayName, p.spec.license))
    Text(
        if (p.metered) {
            stringResource(
                R.string.model_prompt_metered,
                size(p.spec.sizeBytes),
            )
        } else {
            stringResource(R.string.model_prompt_wifi)
        },
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun PromptButtons(
    p: ModelDownloadPrompt,
    onDownload: (ModelDownloadPrompt) -> Unit,
    onNotNow: () -> Unit,
    retry: Boolean = false,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onDownload(p) }, modifier = Modifier.testTag("model-download")) {
            Text(stringResource(if (retry) R.string.model_try_again else R.string.model_prompt_download))
        }
        OutlinedButton(onClick = onNotNow) { Text(stringResource(R.string.model_prompt_not_now)) }
    }
}

@Composable
private fun SetupCard(content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth().testTag("model-setup"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/** Same as ModelSetup's default attempts. */
private const val MAX_ATTEMPTS = 3
