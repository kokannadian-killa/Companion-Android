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
import com.kokannadian.companion.voice.RecognizerAvailability
import com.kokannadian.companion.voice.RecognizerEngine

/**
 * [RecognizerEngine] backed by android.speech.SpeechRecognizer.
 *
 * On-device only by default: it uses the on-device recognizer (Android 12+, when the device has one).
 * The default system recognizer, which may send audio to its provider (e.g. Google), is used only while
 * [allowOnline] returns true, i.e. the user turned on "Allow online speech recognition". Our own code never
 * sends audio anywhere; any network use is the system recognizer service's own (see docs/VOICE.md).
 * All SpeechRecognizer calls are posted to the main thread, as Android requires.
 */
class AndroidRecognizerEngine(
    context: Context,
    private val allowOnline: () -> Boolean = { false },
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
            // The user may have turned online recognition off since this recognizer was created.
            if (recognizer != null && !usingOnDevice && !allowOnline()) {
                recognizer?.destroy()
                recognizer = null
            }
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
                allowOnline() && SpeechRecognizer.isRecognitionAvailable(appContext) -> {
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
            // The on-device recognizer may lack this language pack: retry once on the system recognizer,
            // but only if the user allowed online recognition.
            if (usingOnDevice && allowOnline() && error in LANGUAGE_ERRORS) {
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

        /** True if any recognizer exists (whether or not the user allows the online one). */
        fun isAvailable(context: Context): Boolean = availability(context).let { it.onDevice || it.online }

        fun availability(context: Context): RecognizerAvailability =
            RecognizerAvailability(
                onDevice =
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        SpeechRecognizer.isOnDeviceRecognitionAvailable(context),
                online = SpeechRecognizer.isRecognitionAvailable(context),
            )

        internal fun failureFor(error: Int): RecognitionFailure =
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> RecognitionFailure.NOTHING_HEARD
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> RecognitionFailure.NO_PERMISSION
                else -> RecognitionFailure.ENGINE_ERROR
            }
    }
}
