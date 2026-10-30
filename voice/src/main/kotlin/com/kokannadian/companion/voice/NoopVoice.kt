package com.kokannadian.companion.voice

import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer

/** Placeholders until the Voice team wires Android TextToSpeech / SpeechRecognizer (or on-device models). */
class NoopSpeechSynthesizer : SpeechSynthesizer {
    override suspend fun speak(text: String) = Unit

    override fun stop() = Unit
}

class NoopSpeechRecognizer : SpeechRecognizer {
    override suspend fun listenOnce(): String? = null

    override fun cancel() = Unit
}
