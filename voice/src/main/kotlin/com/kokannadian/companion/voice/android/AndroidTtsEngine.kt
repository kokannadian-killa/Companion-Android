package com.kokannadian.companion.voice.android

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.kokannadian.companion.voice.TtsEngine
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** [TtsEngine] backed by the system TextToSpeech engine (zero APK size, works offline with installed voices). */
class AndroidTtsEngine private constructor(
    private val tts: TextToSpeech,
) : TtsEngine {
    override val maxInputLength: Int = TextToSpeech.getMaxSpeechInputLength()

    override fun speak(
        text: String,
        utteranceId: String,
    ): Boolean = tts.speak(text, TextToSpeech.QUEUE_ADD, Bundle(), utteranceId) == TextToSpeech.SUCCESS

    override fun stop() {
        tts.stop()
    }

    override fun shutdown() = tts.shutdown()

    override fun setListener(listener: TtsEngine.Listener) {
        tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    utteranceId?.let(listener::onStart)
                }

                override fun onDone(utteranceId: String?) {
                    utteranceId?.let(listener::onDone)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    utteranceId?.let(listener::onError)
                }

                override fun onError(
                    utteranceId: String?,
                    errorCode: Int,
                ) {
                    utteranceId?.let(listener::onError)
                }

                override fun onStop(
                    utteranceId: String?,
                    interrupted: Boolean,
                ) {
                    utteranceId?.let(listener::onStopped)
                }
            },
        )
    }

    companion object {
        private const val INIT_TIMEOUT_MS = 5_000L

        /**
         * Binds the system TTS engine and picks a voice for [locale] (falling back to en-US).
         * Returns null if there is no engine, it fails to start, or no usable language is installed.
         */
        suspend fun create(
            context: Context,
            locale: Locale = Locale.getDefault(),
        ): AndroidTtsEngine? {
            var engine: TextToSpeech? = null
            val ok =
                withTimeoutOrNull(INIT_TIMEOUT_MS) {
                    suspendCancellableCoroutine { cont ->
                        engine =
                            TextToSpeech(context.applicationContext) { status ->
                                if (cont.isActive) cont.resume(status == TextToSpeech.SUCCESS)
                            }
                    }
                } ?: false
            val tts = engine ?: return null
            if (!ok || !(tts.trySetLanguage(locale) || tts.trySetLanguage(Locale.US))) {
                tts.shutdown()
                return null
            }
            return AndroidTtsEngine(tts)
        }

        private fun TextToSpeech.trySetLanguage(locale: Locale): Boolean = setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE
    }
}
