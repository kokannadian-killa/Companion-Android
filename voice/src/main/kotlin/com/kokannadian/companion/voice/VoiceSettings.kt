package com.kokannadian.companion.voice

/** User-facing voice preferences, persisted by [VoiceSettingsRepository]. */
data class VoiceSettings(
    /** Read her chat replies aloud. Previews always play. */
    val speakReplies: Boolean = true,
    /** [TtsVoice.name] of the chosen system voice, or null for the engine default. */
    val voiceName: String? = null,
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    /** True once we have shown the system mic prompt (lets us tell "never asked" from "permanently denied"). */
    val micPermissionRequested: Boolean = false,
    /**
     * Off by default: speech-to-text stays on the device. When on, and the phone has no on-device recognizer, the
     * system recognition service is used, and it may send audio to its provider (e.g. Google).
     */
    val allowOnlineRecognition: Boolean = false,
    /** Which engine reads replies aloud. Piper falls back to the system engine whenever it can't speak. */
    val engine: TtsEngineChoice = TtsEngineChoice.SYSTEM,
    /** [com.kokannadian.companion.voice.piper.PiperVoice.id] of the chosen downloaded Piper voice. */
    val piperVoiceId: String? = null,
    /**
     * "Match my companion": with the Piper engine, each companion speaks with its own Piper voice
     * ([RosterVoices]) when that voice is downloaded, else with the system voice. Picking a voice turns it off.
     */
    val piperFollowsCompanion: Boolean = true,
) {
    companion object {
        const val MIN_RATE = 0.5f
        const val MAX_RATE = 2.0f
        const val MIN_PITCH = 0.5f
        const val MAX_PITCH = 2.0f

        fun clampRate(rate: Float) = if (rate.isNaN()) 1.0f else rate.coerceIn(MIN_RATE, MAX_RATE)

        fun clampPitch(pitch: Float) = if (pitch.isNaN()) 1.0f else pitch.coerceIn(MIN_PITCH, MAX_PITCH)
    }
}

/** Speech output engine. */
enum class TtsEngineChoice {
    /** Android's TextToSpeech (default, 0 MB). */
    SYSTEM,

    /** A downloaded Piper voice run by sherpa-onnx on the phone. */
    PIPER,
}

/** A synthesizer that can list voices and take rate, pitch and voice from [VoiceSettings]. */
interface ConfigurableSpeaker {
    fun availableVoices(): List<TtsVoice>

    fun applySettings(settings: VoiceSettings)
}
