package com.kokannadian.companion.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/** Gives the router a Piper engine for an installed voice, or null (not installed, unsupported ABI, failed to load). */
fun interface PiperEngineProvider {
    fun engineFor(voiceId: String): TtsEngine?
}

/**
 * Sends each utterance to Piper when the user chose it and the voice is installed, else to the [system] engine.
 * If Piper refuses an utterance or fails before it starts, the *same* utterance id is re-spoken on the system
 * engine, so [EventedSpeechSynthesizer] still sees exactly one start and one done, and the avatar keeps working.
 * Rate goes to both engines; voice and pitch are system-only (Piper voices have one speaker and no pitch control).
 */
class RoutingTtsEngine(
    private val system: TtsEngine,
    private val piper: PiperEngineProvider,
) : TtsEngine {
    @Volatile private var choice = TtsEngineChoice.SYSTEM

    @Volatile private var piperVoiceId: String? = null

    @Volatile private var rate = 1.0f

    @Volatile private var listener: TtsEngine.Listener? = null

    /** utteranceId -> text, for Piper utterances that have not started yet (so they can fall back). */
    private val pendingPiper = ConcurrentHashMap<String, String>()
    private val wiredPiper: MutableSet<TtsEngine> = ConcurrentHashMap.newKeySet()

    private val _lastFallback = MutableStateFlow<String?>(null)

    /** Why the last Piper utterance fell back to the system voice (null after a Piper utterance starts). */
    val lastFallback: StateFlow<String?> = _lastFallback.asStateFlow()

    /**
     * The chunk size [EventedSpeechSynthesizer] splits replies into: the system engine's limit
     * (TextToSpeech.getMaxSpeechInputLength()), or, while Piper is speaking, at most [PIPER_MAX_CHUNK]. Piper
     * synthesizes a whole chunk before it plays, so shorter, sentence-sized chunks start sooner. A Piper chunk
     * that falls back to the system voice is always short enough for it too.
     */
    override val maxInputLength: Int
        get() {
            val piperEngine = currentPiper() ?: return system.maxInputLength
            return minOf(system.maxInputLength, piperEngine.maxInputLength, PIPER_MAX_CHUNK)
        }

    override fun applyEngineSettings(settings: VoiceSettings) {
        choice = settings.engine
        piperVoiceId = settings.piperVoiceId
    }

    override fun speak(
        text: String,
        utteranceId: String,
    ): Boolean {
        val engine = currentPiper() ?: return system.speak(text, utteranceId)
        pendingPiper[utteranceId] = text
        if (engine.speak(text, utteranceId)) return true
        pendingPiper.remove(utteranceId)
        _lastFallback.value = "Piper voice couldn't speak; using the system voice."
        return system.speak(text, utteranceId)
    }

    override fun stop() {
        pendingPiper.clear()
        system.stop()
        wiredPiper.forEach { it.stop() }
    }

    override fun shutdown() {
        system.shutdown()
        wiredPiper.forEach { it.shutdown() }
    }

    override fun setListener(listener: TtsEngine.Listener) {
        this.listener = listener
        system.setListener(listener)
    }

    override fun availableVoices(): List<TtsVoice> = system.availableVoices()

    override fun setVoice(name: String?): Boolean = system.setVoice(name)

    override fun setSpeechRate(rate: Float) {
        this.rate = rate
        system.setSpeechRate(rate)
        wiredPiper.forEach { it.setSpeechRate(rate) }
    }

    override fun setPitch(pitch: Float) = system.setPitch(pitch)

    private fun currentPiper(): TtsEngine? {
        if (choice != TtsEngineChoice.PIPER) return null
        val id = piperVoiceId ?: return null
        // A Piper lookup that throws (unreadable voice files, say) means the system voice speaks instead.
        val engine =
            try {
                piper.engineFor(id)
            } catch (e: Exception) {
                null
            } ?: return null
        if (wiredPiper.add(engine)) {
            engine.setListener(PiperListener())
            engine.setSpeechRate(rate)
        }
        return engine
    }

    companion object {
        /** Longest chunk sent to Piper (a few sentences): long enough for natural prosody, short enough to start fast. */
        const val PIPER_MAX_CHUNK = 400
    }

    private inner class PiperListener : TtsEngine.Listener {
        override fun onStart(utteranceId: String) {
            if (pendingPiper.remove(utteranceId) != null) _lastFallback.value = null
            listener?.onStart(utteranceId)
        }

        override fun onDone(utteranceId: String) {
            pendingPiper.remove(utteranceId)
            listener?.onDone(utteranceId)
        }

        override fun onError(utteranceId: String) {
            val text = pendingPiper.remove(utteranceId)
            if (text == null) { // already speaking (or stopped): report it as a failed utterance
                listener?.onError(utteranceId)
                return
            }
            _lastFallback.value = "Piper voice failed; using the system voice."
            if (!system.speak(text, utteranceId)) listener?.onError(utteranceId)
        }

        override fun onStopped(utteranceId: String) {
            pendingPiper.remove(utteranceId)
            listener?.onStopped(utteranceId)
        }
    }
}
