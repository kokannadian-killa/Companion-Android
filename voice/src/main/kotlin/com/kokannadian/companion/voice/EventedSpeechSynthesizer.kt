package com.kokannadian.companion.voice

import com.kokannadian.companion.core.voice.SpeechSynthesizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * [SpeechSynthesizer] over a [TtsEngine]. speak() suspends until the text has been spoken (or stopped),
 * and every chunk emits [UtteranceEvent.Started] / [UtteranceEvent.Done].
 * Cancelling the calling coroutine stops speech.
 */
class EventedSpeechSynthesizer(
    private val engine: TtsEngine,
) : SpeechSynthesizer,
    UtteranceEvents,
    ConfigurableSpeaker,
    AutoCloseable {
    override fun availableVoices(): List<TtsVoice> = engine.availableVoices()

    override fun applySettings(settings: VoiceSettings) {
        engine.applyEngineSettings(settings)
        engine.setSpeechRate(settings.speechRate)
        engine.setPitch(settings.pitch)
        // An uninstalled saved voice falls back to the engine default rather than failing.
        if (!engine.setVoice(settings.voiceName) && settings.voiceName != null) engine.setVoice(null)
    }

    private val pending = ConcurrentHashMap<String, CompletableDeferred<UtteranceEvent.Done>>()
    private val started: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val nextId = AtomicLong()

    private val _utteranceEvents = MutableSharedFlow<UtteranceEvent>(extraBufferCapacity = 64)
    override val utteranceEvents: SharedFlow<UtteranceEvent> = _utteranceEvents.asSharedFlow()

    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        engine.setListener(
            object : TtsEngine.Listener {
                override fun onStart(utteranceId: String) {
                    if (pending.containsKey(utteranceId) && started.add(utteranceId)) {
                        _isSpeaking.value = true
                        _utteranceEvents.tryEmit(UtteranceEvent.Started(utteranceId))
                    }
                }

                override fun onDone(utteranceId: String) = finish(UtteranceEvent.Done(utteranceId))

                override fun onError(utteranceId: String) = finish(UtteranceEvent.Done(utteranceId, failed = true))

                override fun onStopped(utteranceId: String) = finish(UtteranceEvent.Done(utteranceId, interrupted = true))
            },
        )
    }

    /** speak() calls in progress: [isSpeaking] stays true between one chunk's Done and the next chunk's Started. */
    private val activeSpeaks = AtomicInteger()

    override suspend fun speak(text: String) {
        activeSpeaks.incrementAndGet()
        try {
            speakChunks(chunkForTts(text, engine.maxInputLength))
        } finally {
            activeSpeaks.decrementAndGet()
            if (started.isEmpty()) _isSpeaking.value = false
        }
    }

    /** One utterance per chunk, in order; each emits its own Started / Done (the avatar's TALKING follows them). */
    private suspend fun speakChunks(chunks: List<String>) {
        for (chunk in chunks) {
            val id = "u${nextId.incrementAndGet()}"
            val done = CompletableDeferred<UtteranceEvent.Done>()
            pending[id] = done
            if (!engine.speak(chunk, id)) {
                finish(UtteranceEvent.Done(id, failed = true))
                return
            }
            val result =
                try {
                    done.await()
                } catch (c: CancellationException) {
                    stop()
                    throw c
                }
            // stop() or an engine error ends the whole speak() call, not just this chunk.
            if (result.interrupted || result.failed) return
        }
    }

    override fun stop() {
        engine.stop()
        // Engines don't always call onStop for queued items, so complete everything ourselves.
        pending.keys.toList().forEach { finish(UtteranceEvent.Done(it, interrupted = true)) }
    }

    override fun close() {
        stop()
        engine.shutdown()
    }

    /** Completes an utterance once. Done is only emitted for utterances that emitted Started. */
    private fun finish(event: UtteranceEvent.Done) {
        val done = pending.remove(event.utteranceId) ?: return
        if (started.remove(event.utteranceId)) _utteranceEvents.tryEmit(event)
        if (started.isEmpty() && activeSpeaks.get() == 0) _isSpeaking.value = false
        done.complete(event)
    }
}

/**
 * Splits [text] into pieces of at most [max] chars, preferring sentence, then word, boundaries.
 * Blank input yields nothing.
 */
fun chunkForTts(
    text: String,
    max: Int = TtsEngine.DEFAULT_MAX_INPUT,
): List<String> {
    require(max > 0)
    val out = mutableListOf<String>()
    var rest = text.trim()
    while (rest.isNotEmpty()) {
        if (rest.length <= max) {
            out += rest
            break
        }
        val window = rest.substring(0, max)
        val cut =
            listOf(". ", "! ", "? ", "… ", "\n").maxOf { window.lastIndexOf(it) }.takeIf { it > 0 }?.plus(1)
                ?: window.lastIndexOf(' ').takeIf { it > 0 }
                ?: max
        out += rest.substring(0, cut).trim()
        rest = rest.substring(cut).trim()
    }
    return out.filter { it.isNotEmpty() }
}
