package com.kokannadian.companion.voice.android

import com.kokannadian.companion.voice.RecognitionFailure
import com.kokannadian.companion.voice.RecognizerEngine

/**
 * Guards for android.speech.SpeechRecognizer calls, which run on the main thread: a framework RuntimeException
 * (a recognizer service that's gone or disabled, a SecurityException from a mic blocked by policy) must not crash
 * the app. Callers turn it into the normal recognition failure, so the user sees the usual notice and can type.
 * Errors (out of memory and the like) are not caught. Nothing is logged (R14).
 */
internal object RecognizerCalls {
    /** Runs [block]; a RuntimeException (SecurityException included) goes to [onFailure] instead of being thrown. */
    inline fun <T> guard(
        onFailure: (RuntimeException) -> T,
        block: () -> T,
    ): T =
        try {
            block()
        } catch (e: RuntimeException) {
            onFailure(e)
        }
}

/**
 * One listening session's callback that ends at most once, as [RecognizerEngine.start] promises: after onResult or
 * onFailure (from the recognizer, or from a guarded call that threw), every later end is dropped.
 */
internal class OnceCallback(
    private val callback: RecognizerEngine.Callback,
) : RecognizerEngine.Callback {
    var ended = false
        private set

    override fun onReady() {
        if (!ended) callback.onReady()
    }

    override fun onPartial(text: String) {
        if (!ended) callback.onPartial(text)
    }

    override fun onResult(text: String?) {
        if (ended) return
        ended = true
        callback.onResult(text)
    }

    override fun onFailure(failure: RecognitionFailure) {
        if (ended) return
        ended = true
        callback.onFailure(failure)
    }
}
