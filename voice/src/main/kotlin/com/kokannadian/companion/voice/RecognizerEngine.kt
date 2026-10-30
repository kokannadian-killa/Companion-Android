package com.kokannadian.companion.voice

/** Why a recognition session ended without a transcript. */
enum class RecognitionFailure {
    /** Nothing (understandable) was said: no match or speech timeout. Not an error for the user. */
    NOTHING_HEARD,

    /** RECORD_AUDIO was not granted. */
    NO_PERMISSION,

    /** The recognizer is busy, the language is unavailable, audio failed, etc. */
    ENGINE_ERROR,
}

/** Thin seam over android.speech.SpeechRecognizer so the listening logic is JVM-testable. */
interface RecognizerEngine {
    /** Starts one listening session. Exactly one of onResult / onFailure ends it. */
    fun start(callback: Callback)

    /** Push-to-talk release: stop capturing audio and deliver the final result. */
    fun stopListening()

    /** Abort without a result. The engine must not call back after cancel(). */
    fun cancel()

    fun destroy()

    interface Callback {
        fun onReady() {}

        fun onPartial(text: String) {}

        fun onResult(text: String?)

        fun onFailure(failure: RecognitionFailure)
    }
}

class RecognitionException(
    val failure: RecognitionFailure,
) : Exception("speech recognition failed: $failure")
