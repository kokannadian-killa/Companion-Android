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
 * All SpeechRecognizer calls are posted to the main thread, as Android requires, and guarded ([RecognizerCalls]): a
 * framework exception ends the session with [RecognitionFailure.ENGINE_ERROR] instead of crashing the app.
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
    private var active: OnceCallback? = null // the current session's callback, main thread only

    /** True when the current recognizer is the on-device one. */
    val isOnDevice: Boolean get() = usingOnDevice

    override fun start(callback: RecognizerEngine.Callback) =
        onMain {
            val id = ++session
            val once = OnceCallback(callback).also { active = it }
            // The user may have turned online recognition off since this recognizer was created.
            if (recognizer != null && !usingOnDevice && !allowOnline()) dropRecognizer()
            // Every framework call is guarded: one that throws ends the session with the normal failure.
            val started =
                RecognizerCalls.guard({ false }) {
                    val r = recognizer ?: createRecognizer() ?: return@guard false
                    r.setRecognitionListener(Listener(id, once))
                    r.startListening(intent())
                    true
                }
            if (!started) failSession(id, once)
        }

    override fun stopListening() =
        onMain {
            RecognizerCalls.guard({
                dropRecognizer()
                active?.let { failSession(session, it) }
            }) { recognizer?.stopListening() }
        }

    override fun cancel() =
        onMain {
            session++ // drop late callbacks from the cancelled session
            active = null
            RecognizerCalls.guard({ dropRecognizer() }) { recognizer?.cancel() }
        }

    override fun destroy() =
        onMain {
            session++
            active = null
            dropRecognizer()
        }

    /** Ends session [id] with the normal engine-error failure and drops the recognizer, so the next try starts fresh. */
    private fun failSession(
        id: Int,
        callback: OnceCallback,
    ) {
        dropRecognizer()
        if (id != session) return
        session++ // late callbacks from the broken recognizer are ignored
        active = null
        callback.onFailure(RecognitionFailure.ENGINE_ERROR)
    }

    /** Destroys and forgets the recognizer; a destroy that throws is ignored (it's being thrown away). */
    private fun dropRecognizer() {
        val r = recognizer
        recognizer = null
        RecognizerCalls.guard({}) { r?.destroy() }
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
        private val callback: OnceCallback,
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
            if (!live) return
            active = null
            callback.onResult(best(results))
        }

        override fun onError(error: Int) {
            if (!live) return
            // The on-device recognizer may lack this language pack: retry once on the system recognizer,
            // but only if the user allowed online recognition.
            if (usingOnDevice && allowOnline() && error in LANGUAGE_ERRORS) {
                dropRecognizer()
                val retried =
                    RecognizerCalls.guard({ false }) {
                        val fallback = createRecognizer(preferOnDevice = false) ?: return@guard false
                        fallback.setRecognitionListener(Listener(id, callback))
                        fallback.startListening(intent())
                        true
                    }
                if (retried) return
                dropRecognizer() // a retry that threw leaves nothing half-started
            }
            active = null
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
