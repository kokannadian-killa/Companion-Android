package com.kokannadian.companion.voice

import com.kokannadian.companion.core.voice.SpeechRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Recognizer that supports push-to-talk: [stopListening] ends capture early and keeps what was said. */
interface PushToTalkRecognizer : SpeechRecognizer {
    fun stopListening()

    /** Live partial transcript of the current session, or "" when idle. */
    val partialTranscript: StateFlow<String>
}

/**
 * [SpeechRecognizer] over a [RecognizerEngine].
 * listenOnce() returns the transcript, or null if nothing was heard or the session was cancelled.
 * It throws [RecognitionException] for missing permission or engine errors.
 * Only one session runs at a time; a new listenOnce() cancels the previous one.
 */
class EventedSpeechRecognizer(
    private val engine: RecognizerEngine,
) : PushToTalkRecognizer,
    AutoCloseable {
    private var session: CompletableDeferred<String?>? = null
    private val lock = Any()

    private val _partialTranscript = MutableStateFlow("")
    override val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    override suspend fun listenOnce(): String? {
        val mine = CompletableDeferred<String?>()
        val previous = synchronized(lock) { session.also { session = mine } }
        if (previous != null) {
            engine.cancel()
            previous.complete(null)
        }
        _partialTranscript.value = ""
        engine.start(
            object : RecognizerEngine.Callback {
                override fun onPartial(text: String) {
                    if (isCurrent(mine)) _partialTranscript.value = text
                }

                override fun onResult(text: String?) {
                    end(mine) { it.complete(text?.trim()?.takeIf(String::isNotEmpty)) }
                }

                override fun onFailure(failure: RecognitionFailure) {
                    end(mine) {
                        if (failure == RecognitionFailure.NOTHING_HEARD) {
                            it.complete(null)
                        } else {
                            it.completeExceptionally(RecognitionException(failure))
                        }
                    }
                }
            },
        )
        return try {
            mine.await()
        } catch (c: CancellationException) {
            if (end(mine) { it.complete(null) }) engine.cancel()
            throw c
        }
    }

    override fun stopListening() {
        if (synchronized(lock) { session != null }) engine.stopListening()
    }

    override fun cancel() {
        val current = synchronized(lock) { session.also { session = null } } ?: return
        engine.cancel()
        _partialTranscript.value = ""
        current.complete(null)
    }

    override fun close() {
        cancel()
        engine.destroy()
    }

    private fun isCurrent(d: CompletableDeferred<String?>) = synchronized(lock) { session === d }

    /** Ends [d] if it is still the current session; returns whether it was. */
    private inline fun end(
        d: CompletableDeferred<String?>,
        block: (CompletableDeferred<String?>) -> Unit,
    ): Boolean {
        val current = synchronized(lock) { (session === d).also { if (it) session = null } }
        if (current) {
            _partialTranscript.value = ""
            block(d)
        }
        return current
    }
}
