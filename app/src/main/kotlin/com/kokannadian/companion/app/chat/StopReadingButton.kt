package com.kokannadian.companion.app.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R

/**
 * **Stop** above the chat input while a reply is being read aloud ([com.kokannadian.companion.voice.VoiceController.isSpeaking]).
 * It uses the same stop as sending a message or tapping Mic ([ChatVoiceBridge.stopSpeaking]): the reading stops and the
 * rest of that reply is dropped; the bubble stays. Hidden whenever she isn't speaking (and always with the no-op voice).
 */
@Composable
internal fun StopReading(voice: ChatVoice) {
    val speaking by voice.controller.isSpeaking.collectAsState()
    StopReadingButton(speaking, onStop = voice.bridge::stopSpeaking)
}

@Composable
internal fun StopReadingButton(
    speaking: Boolean,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!speaking) return
    val label = stringResource(R.string.chat_stop_reading_label)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(
            onClick = onStop,
            modifier =
                Modifier
                    .heightIn(min = MIN_TOUCH)
                    .widthIn(min = MIN_TOUCH)
                    .testTag(STOP_READING_TAG)
                    .semantics { contentDescription = label },
        ) { Text(stringResource(R.string.chat_stop_reading)) }
    }
}

const val STOP_READING_TAG = "chat-stop-reading"

private val MIN_TOUCH = 48.dp
