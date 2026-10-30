package com.kokannadian.companion.voice.android

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.kokannadian.companion.voice.TtsEngine
import com.kokannadian.companion.voice.TtsVoice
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

    /** The voice picked at startup for the device locale; "default" in Voice settings restores it. */
    private val defaultVoice: Voice? = runCatching { tts.voice }.getOrNull()

    override fun availableVoices(): List<TtsVoice> {
        val voices = runCatching { tts.voices }.getOrNull().orEmpty()
        val lang = Locale.getDefault().language
        return voices
            .asSequence()
            .filter { !it.isNetworkConnectionRequired }
            .filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
            .sortedWith(compareBy<Voice>({ it.locale.language != lang }, { it.locale.displayName }, { it.name }))
            .map { TtsVoice(name = it.name, label = "${it.locale.displayName} · ${it.name}", languageTag = it.locale.toLanguageTag()) }
            .toList()
    }

    override fun setVoice(name: String?): Boolean {
        val target =
            if (name == null) {
                defaultVoice
            } else {
                runCatching { tts.voices }.getOrNull()?.firstOrNull { it.name == name }
            } ?: return name == null
        return tts.setVoice(target) == TextToSpeech.SUCCESS
    }

    override fun setSpeechRate(rate: Float) {
        tts.setSpeechRate(rate)
    }

    override fun setPitch(pitch: Float) {
        tts.setPitch(pitch)
    }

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
