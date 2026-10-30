package com.kokannadian.companion.voice.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.EventedSpeechRecognizer
import com.kokannadian.companion.voice.EventedSpeechSynthesizer
import com.kokannadian.companion.voice.NoopSpeechRecognizer
import com.kokannadian.companion.voice.NoopSpeechSynthesizer
import com.kokannadian.companion.voice.RoutingTtsEngine
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CoroutineScope

/**
 * Builds the app's [VoiceController] from Android's built-in engines (plus optional downloaded Piper voices).
 * Each half falls back to the no-op implementation on its own when the device lacks it,
 * so a phone without a recognizer can still speak, and vice versa.
 *
 * Call from the main thread, e.g. `val voice = VoiceFactory.create(this, lifecycleScope)`, and
 * `voice.close()` in onDestroy.
 */
object VoiceFactory {
    suspend fun create(
        context: Context,
        scope: CoroutineScope,
    ): VoiceController {
        val app = context.applicationContext
        // System TTS, plus downloaded Piper voices when the user picks one (falls back to system TTS on failure).
        val piper = PiperVoices.engineProvider(PiperVoices.manager(app))
        val synthesizer: SpeechSynthesizer =
            AndroidTtsEngine
                .create(app)
                ?.let { RoutingTtsEngine(it, piper) }
                ?.let(::EventedSpeechSynthesizer) ?: NoopSpeechSynthesizer()
        // On-device speech-to-text only, unless the user allows online recognition (VoiceSettings).
        var controller: VoiceController? = null
        val allowOnline = { controller?.settings?.value?.allowOnlineRecognition == true }
        val recognizer: SpeechRecognizer =
            if (AndroidRecognizerEngine.isAvailable(app)) {
                EventedSpeechRecognizer(AndroidRecognizerEngine(app, allowOnline))
            } else {
                NoopSpeechRecognizer()
            }
        return VoiceController(
            synthesizer = synthesizer,
            recognizer = recognizer,
            scope = scope,
            hasMicPermission = { hasMicPermission(app) },
            speechInput = { AndroidRecognizerEngine.availability(app) },
        ).also { controller = it }
    }

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** The only runtime permission :voice needs; pass it to the screen's permission launcher. */
    const val MIC_PERMISSION: String = Manifest.permission.RECORD_AUDIO
}
