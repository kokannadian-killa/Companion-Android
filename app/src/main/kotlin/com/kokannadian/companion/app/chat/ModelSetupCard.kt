package com.kokannadian.companion.app.chat

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelDownloadPrompt
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.chat.llm.StorageCheck
import java.util.Locale

/**
 * The "getting ready" card above the input (Companion Lead, 2026-10-30). Shown only while [readiness] is
 * [ChatReadiness.NOT_READY] (native build, model not loaded), and then always, in every model state: it names the
 * companion, gives the status ([GettingReady]: checking, the size / Wi-Fi prompt, download progress, loading, a failure
 * with its retry, or "can't run on this phone") and says the message waits in the box (crisis sends still go through).
 * Nothing downloads before "Download". "Not now" only collapses the details: the title, status and a Set up button stay.
 * Nothing at all with no native model (ECHO: the placeholder banner covers it) or once the model answers.
 * While downloading, Cancel ([onCancelDownload]) stops it, deletes the partial file and brings back Download.
 */
@Composable
fun ModelSetupCard(
    readiness: ChatReadiness,
    state: ModelState,
    dismissed: Boolean,
    companionName: String,
    prompt: () -> ModelDownloadPrompt?,
    onDownload: (ModelDownloadPrompt) -> Unit,
    onRetryLoad: () -> Unit,
    onNotNow: () -> Unit,
    onSetUp: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    val step = GettingReady.of(readiness, state) ?: return
    val context = LocalContext.current
    val size = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
    SetupCard {
        Text(stringResource(R.string.model_ready_title, companionName), style = MaterialTheme.typography.titleSmall)
        when (step) {
            GettingReady.CHECKING -> Text(stringResource(R.string.model_ready_checking))
            GettingReady.NEEDS_DOWNLOAD -> Text(stringResource(R.string.model_ready_needs_download, companionName))
            GettingReady.DOWNLOADING -> {
                val d = state as ModelState.Downloading
                val pct = if (d.total > 0) (d.bytes * 100 / d.total).toInt().coerceIn(0, 100) else 0
                Text(stringResource(R.string.model_downloading, pct, size(d.bytes), size(d.total)))
                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                if (d.attempt > 1) Text(stringResource(R.string.model_retrying, d.attempt, MAX_ATTEMPTS))
                CancelDownloadButton(onCancelDownload)
            }
            GettingReady.LOADING -> Text(stringResource(R.string.model_loading))
            GettingReady.FAILED_DOWNLOAD -> Text(stringResource(R.string.model_failed_download))
            GettingReady.FAILED_CHECKSUM -> Text(stringResource(R.string.model_failed_checksum))
            GettingReady.FAILED_LOAD -> Text(stringResource(R.string.model_failed_load))
            GettingReady.FAILED_STORAGE -> {
                val gb = StorageCheck.freeUpGbText((state as ModelState.Failed).shortBytes, Locale.getDefault())
                Text(stringResource(R.string.model_failed_storage, gb))
            }
            GettingReady.CANT_RUN_RAM -> Text(stringResource(R.string.model_cant_run_ram, companionName))
            GettingReady.CANT_RUN_MEMORY_NOW -> Text(stringResource(R.string.model_cant_run_memory_now))
            GettingReady.CANT_RUN_CRASHED -> Text(stringResource(R.string.model_cant_run_crashed, companionName))
            GettingReady.UNAVAILABLE -> Text(stringResource(R.string.model_ready_unavailable, companionName))
        }
        // "Stays in the box until ready" would be untrue when the model can't run here.
        if (!step.cantRun || step == GettingReady.CANT_RUN_MEMORY_NOW) {
            Text(stringResource(R.string.model_ready_held, companionName), style = MaterialTheme.typography.bodySmall)
        }
        val needsAction = step == GettingReady.NEEDS_DOWNLOAD || step.retry != null
        when {
            !needsAction -> Unit
            dismissed ->
                OutlinedButton(onClick = onSetUp, modifier = Modifier.testTag("model-set-up")) {
                    Text(stringResource(R.string.model_ready_set_up))
                }
            step.retry == GettingReady.Retry.LOAD ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRetryLoad) { Text(stringResource(R.string.model_try_again)) }
                    OutlinedButton(onClick = onNotNow) { Text(stringResource(R.string.model_prompt_not_now)) }
                }
            // First download, or trying again after a failed one: the same size / Wi-Fi facts and a fresh tap.
            else ->
                prompt()?.let { p ->
                    Text(stringResource(R.string.model_prompt_title, companionName), style = MaterialTheme.typography.titleSmall)
                    PromptBody(p, size)
                    PromptButtons(p, onDownload, onNotNow, retry = step.retry != null)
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

/** Cancel while downloading: a labelled button for TalkBack with a touch target of at least 48dp. */
@Composable
private fun CancelDownloadButton(onCancel: () -> Unit) {
    val label = stringResource(R.string.model_download_cancel_label)
    OutlinedButton(
        onClick = onCancel,
        modifier =
            Modifier
                .heightIn(min = MIN_TOUCH)
                .widthIn(min = MIN_TOUCH)
                .testTag(CANCEL_DOWNLOAD_TAG)
                .semantics { contentDescription = label },
    ) {
        Text(stringResource(R.string.model_download_cancel))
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

/** Test tag of the Cancel button shown while the model downloads. */
const val CANCEL_DOWNLOAD_TAG = "model-download-cancel"

/** Smallest touch target for the card's buttons (Android accessibility guideline). */
private val MIN_TOUCH = 48.dp

/** Same as ModelSetup's default attempts. */
private const val MAX_ATTEMPTS = 3
