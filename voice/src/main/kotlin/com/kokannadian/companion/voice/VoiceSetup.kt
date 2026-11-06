package com.kokannadian.companion.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where "Set up voice" can take the user, only after they confirm ([VoiceSetupPrompt]). */
enum class VoiceSetupTarget { SPEECH_SETTINGS, SPEECH_ENGINE_ON_PLAY }

/** An Android intent, as plain data so the fallbacks are JVM-testable; `voice.android.toIntent` builds the real one. */
data class IntentSpec(
    val action: String,
    val data: String? = null,
)

/**
 * The intents behind "Set up voice". Only screens the user then acts on themselves: the system text-to-speech
 * settings, or the Play Store page for a speech engine. There is no install path (no package installer, no APK, no
 * install permission) and nothing opens without a confirm tap.
 */
object VoiceSetup {
    /** android.speech.tts: the system "Text-to-speech output" screen (not in the public Settings constants). */
    const val ACTION_TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"

    /** `Settings.ACTION_SETTINGS`. */
    const val ACTION_SETTINGS = "android.settings.SETTINGS"

    /** `Intent.ACTION_VIEW`. */
    const val ACTION_VIEW = "android.intent.action.VIEW"

    const val ENGINE_PACKAGE = "com.google.android.tts"
    const val MARKET_URI = "market://details?id=$ENGINE_PACKAGE"
    const val PLAY_WEB_URI = "https://play.google.com/store/apps/details?id=$ENGINE_PACKAGE"

    /** In the order to try them: the first one the phone can open is used. */
    fun intents(target: VoiceSetupTarget): List<IntentSpec> =
        when (target) {
            VoiceSetupTarget.SPEECH_SETTINGS -> listOf(IntentSpec(ACTION_TTS_SETTINGS), IntentSpec(ACTION_SETTINGS))
            VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY -> listOf(IntentSpec(ACTION_VIEW, MARKET_URI), IntentSpec(ACTION_VIEW, PLAY_WEB_URI))
        }

    /** No engine at all: a new engine is needed, so Play is suggested first; otherwise the engine's own settings. */
    fun suggested(reason: SpeechOutputUnavailable?): VoiceSetupTarget =
        if (reason == SpeechOutputUnavailable.NO_ENGINE) VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY else VoiceSetupTarget.SPEECH_SETTINGS

    /** Tries [specs] in order with [start] (false = the phone can't open it); returns the one that opened, or null. */
    fun launchFirst(
        specs: List<IntentSpec>,
        start: (IntentSpec) -> Boolean,
    ): IntentSpec? = specs.firstOrNull(start)
}

/**
 * The confirm step in front of [VoiceSetup]: [request] only opens the dialog, [choose] changes the selection, and
 * only [confirm] hands back a target to open. Dismissing, or confirming with no dialog open, opens nothing.
 */
class VoiceSetupPrompt {
    private val _choice = MutableStateFlow<VoiceSetupTarget?>(null)

    /** The dialog's selected option while it's open; null when it's closed. */
    val choice: StateFlow<VoiceSetupTarget?> = _choice.asStateFlow()

    fun request(reason: SpeechOutputUnavailable?) {
        _choice.value = VoiceSetup.suggested(reason)
    }

    fun choose(target: VoiceSetupTarget) {
        if (_choice.value != null) _choice.value = target
    }

    fun dismiss() {
        _choice.value = null
    }

    /** The user tapped the dialog's confirm button: the target to open, or null if no dialog was open. */
    fun confirm(): VoiceSetupTarget? = _choice.value.also { _choice.value = null }
}
