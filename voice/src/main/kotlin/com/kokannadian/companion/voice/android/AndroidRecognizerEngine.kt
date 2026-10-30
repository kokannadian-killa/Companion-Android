package com.kokannadian.companion.voice.android

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.kokannadian.companion.voice.RecognitionFailure
import com.kokannadian.companion.voice.RecognizerEngine

/**
 * [RecognizerEngine] backed by android.speech.SpeechRecognizer.
 *
 * Prefers the on-device recognizer (Android 12+, when the device has one). Otherwise it uses the
 * default system recognizer with EXTRA_PREFER_OFFLINE. Our app never needs INTERNET for this: any
 * network use is the system recognizer service's own (see docs/VOICE.md, "Questions for Ko").
 * All SpeechRecognizer calls are posted to the main thread, as Android requires.
 */
class AndroidRecognizerEngine(
    context: Context,
    private val allowSystemFallback: Boolean = true,
) : RecognizerEngine {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var session = 0

    /** True when the current recognizer is the on-device one. */
    val isOnDevice: Boolean get() = usingOnDevice

    override fun start(callback: RecognizerEngine.Callback) =
        onMain {
            val id = ++session
            val r = recognizer ?: createRecognizer() ?: return@onMain callback.onFailure(RecognitionFailure.ENGINE_ERROR)
            r.setRecognitionListener(Listener(id, callback))
            r.startListening(intent())
        }

    override fun stopListening() = onMain { recognizer?.stopListening() }

    override fun cancel() =
        onMain {
            session++ // drop late callbacks from the cancelled session
            recognizer?.cancel()
        }

    override fun destroy() =
        onMain {
            session++
            recognizer?.destroy()
            recognizer = null
        }

    private fun createRecognizer(preferOnDevice: Boolean = true): SpeechRecognizer? {
        val r =
            when {
                preferOnDevice &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) -> {
                    usingOnDevice = true
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                }
                allowSystemFallback && SpeechRecognizer.isRecognitionAvailable(appContext) -> {
                    usingOnDevice = false
                    SpeechRecognizer.createSpeechRecognizer(appContext)
                }
                else -> null
            }
        recognizer = r
        return r
    }

    private fun intent() =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
        }

    private inner class Listener(
        private val id: Int,
        private val callback: RecognizerEngine.Callback,
    ) : RecognitionListener {
        private val live get() = id == session

        override fun onReadyForSpeech(params: Bundle?) {
            if (live) callback.onReady()
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onEvent(
            eventType: Int,
            params: Bundle?,
        ) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            if (live) best(partialResults)?.let(callback::onPartial)
        }

        override fun onResults(results: Bundle?) {
            if (live) callback.onResult(best(results))
        }

        override fun onError(error: Int) {
            if (!live) return
            // The on-device recognizer may lack this language pack: retry once on the system recognizer.
            if (usingOnDevice && allowSystemFallback && error in LANGUAGE_ERRORS) {
                recognizer?.destroy()
                recognizer = null
                val fallback = createRecognizer(preferOnDevice = false)
                if (fallback != null) {
                    fallback.setRecognitionListener(Listener(id, callback))
                    fallback.startListening(intent())
                    return
                }
            }
            callback.onFailure(failureFor(error))
        }

        private fun best(b: Bundle?): String? = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
    }

    private inline fun onMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { block() }
    }

    companion object {
        // SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE (API 31).
        private val LANGUAGE_ERRORS = setOf(12, 13)

        fun isAvailable(context: Context): Boolean =
            SpeechRecognizer.isRecognitionAvailable(context) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context))

        internal fun failureFor(error: Int): RecognitionFailure =
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> RecognitionFailure.NOTHING_HEARD
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> RecognitionFailure.NO_PERMISSION
                else -> RecognitionFailure.ENGINE_ERROR
            }
    }
}
