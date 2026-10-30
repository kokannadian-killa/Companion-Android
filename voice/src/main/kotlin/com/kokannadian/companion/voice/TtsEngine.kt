package com.kokannadian.companion.voice

/**
 * Thin seam over android.speech.tts.TextToSpeech so the speaking logic is JVM-testable.
 * Callbacks may arrive on any thread.
 */
interface TtsEngine {
    /** Queues [text]; returns false if the engine refused it. */
    fun speak(
        text: String,
        utteranceId: String,
    ): Boolean

    fun stop()

    fun shutdown()

    /** Longest text the engine accepts in one call. */
    val maxInputLength: Int get() = DEFAULT_MAX_INPUT

    fun setListener(listener: Listener)

    interface Listener {
        fun onStart(utteranceId: String)

        fun onDone(utteranceId: String)

        fun onError(utteranceId: String)

        fun onStopped(utteranceId: String)
    }

    companion object {
        /** TextToSpeech.getMaxSpeechInputLength() is 4000 on AOSP. */
        const val DEFAULT_MAX_INPUT = 4000
    }
}
