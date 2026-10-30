package com.kokannadian.companion.core.voice

interface SpeechSynthesizer {
    suspend fun speak(text: String)

    fun stop()
}

interface SpeechRecognizer {
    /** Listens once and returns the transcript, or null if nothing was heard / cancelled. */
    suspend fun listenOnce(): String?

    fun cancel()
}
