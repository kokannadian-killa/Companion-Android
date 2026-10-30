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

    /** Installed, offline-capable voices. Empty if the engine can't list them. */
    fun availableVoices(): List<TtsVoice> = emptyList()

    /** Selects a voice by [TtsVoice.name]; null restores the engine default. Returns false if it isn't available. */
    fun setVoice(name: String?): Boolean = false

    /** 1.0 is normal speed. */
    fun setSpeechRate(rate: Float) = Unit

    /** 1.0 is normal pitch. */
    fun setPitch(pitch: Float) = Unit

    /** Engine choice (System / Piper) for engines that route between several; others ignore it. */
    fun applyEngineSettings(settings: VoiceSettings) = Unit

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

/** A system TTS voice the user can pick in Voice settings. [name] is the stable id we persist. */
data class TtsVoice(
    val name: String,
    /** Human-readable label, e.g. "English (United States) · en-us-x-tpf-local". */
    val label: String,
    /** BCP-47 tag, e.g. "en-US". */
    val languageTag: String,
)
