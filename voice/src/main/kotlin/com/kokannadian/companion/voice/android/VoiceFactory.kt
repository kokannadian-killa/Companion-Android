package com.kokannadian.companion.voice.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.EventedSpeechRecognizer
import com.kokannadian.companion.voice.EventedSpeechSynthesizer
import com.kokannadian.companion.voice.NoopSpeechRecognizer
import com.kokannadian.companion.voice.RecoverableTtsEngine
import com.kokannadian.companion.voice.RoutingTtsEngine
import com.kokannadian.companion.voice.SystemSpeechOutput
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.piper.installedIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map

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
        val manager = PiperVoices.manager(app)
        val piper = PiperVoices.engineProvider(manager)
        // The system engine may be missing or broken; it's bound again on resume (VoiceController.refreshSpeechOutput),
        // so coming back from the phone's speech settings turns voice on without restarting the app.
        val system = RecoverableTtsEngine()
        val speechOutput = SystemSpeechOutput(AndroidTtsEngine.open(app), system) { AndroidTtsEngine.open(app) }
        val synthesizer: SpeechSynthesizer = EventedSpeechSynthesizer(RoutingTtsEngine(system, piper))
        // On-device speech-to-text only, unless the user allows online recognition (VoiceSettings).
        var controller: VoiceController? = null
        val allowOnline = { controller?.settings?.value?.allowOnlineRecognition == true }
        // No microphone (the manifest marks it optional, K26): no recognizer at all, so nothing can ask for RECORD_AUDIO.
        val microphone = hasMicrophone(app)
        val recognizer: SpeechRecognizer =
            if (microphone && AndroidRecognizerEngine.isAvailable(app)) {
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
            speechOutput = speechOutput,
            hasMicrophone = microphone,
        ).also {
            controller = it
            // Each companion's own Piper voice is used once it's downloaded (RosterVoices); system voice otherwise.
            it.bindInstalledPiperVoices(manager.states.map { it.installedIds() })
        }
    }

    /**
     * Logs why voice didn't start (the app then runs the chat text-only). Only the exception and its stack: no chat
     * text, no transcript, no settings values. Kept in :voice because :app has no logging calls (R14).
     */
    fun reportStartFailure(cause: Throwable) {
        runCatching { Log.w(TAG, "Voice failed to start (${cause.javaClass.name}); chat is text-only", cause) }
    }

    private const val TAG = "VoiceFactory"

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** False on devices without a microphone (some tablets, Chromebooks, TVs): voice input is then hidden (K26). */
    fun hasMicrophone(context: Context): Boolean = context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

    /** The only runtime permission :voice needs; pass it to the screen's permission launcher. */
    const val MIC_PERMISSION: String = Manifest.permission.RECORD_AUDIO
}
