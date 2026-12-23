package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.overlay.OverlayVoiceHook

import android.content.Context
import androidx.annotation.MainThread
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.android.PushToTalkForeground
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.android.voiceSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Builds the overlay push-to-talk session and registers it as `OverlayHooks.voice`. The overlay service calls
 * [install] in onCreate and [uninstall] in onDestroy (the one line each Actions adds). Until the session is ready
 * (system TTS init), `OverlayHooks.voice` stays null and a long-press does nothing, as their default.
 *
 * Wiring: its own [VoiceController] (system TTS + on-device STT, bound to the saved Voice settings, so "Speak replies"
 * and the online opt-in apply), the shared [ChatSession] (same gate and conversation as the chat screen), the
 * `microphone` foreground service, and [MicPermissionActivity] for a missing permission. The app holds
 * SYSTEM_ALERT_WINDOW while the overlay runs, which lets it open that activity from the background.
 */
object OverlayVoiceInstaller {
    private var scope: CoroutineScope? = null
    private var voice: VoiceController? = null
    private var session: OverlayVoiceSession? = null

    @MainThread
    fun install(context: Context) {
        if (scope != null) return
        val app = context.applicationContext
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        s.launch {
            val chat = ChatSession.get(app)
            val v = VoiceFactory.create(app, s).also { voice = it }
            v.bindSettings(app.voiceSettingsRepository().settings)
            val created =
                OverlayVoiceSession(
                    voice = v,
                    chat = chat.controller.state,
                    submit = chat::submit,
                    foreground = PushToTalkForeground(app),
                    surface = OverlayHooksSurface,
                    hasMicPermission = { VoiceFactory.hasMicPermission(app) },
                    openMicPermission = { app.startActivity(MicPermissionActivity.intent(app)) },
                    scope = s,
                )
            session = created
            OverlayHooks.voice = created
        }
    }

    @MainThread
    fun uninstall() {
        val current = session
        if (current != null && OverlayHooks.voice === current) OverlayHooks.voice = null
        current?.close()
        voice?.close()
        scope?.cancel()
        session = null
        voice = null
        scope = null
    }
}
