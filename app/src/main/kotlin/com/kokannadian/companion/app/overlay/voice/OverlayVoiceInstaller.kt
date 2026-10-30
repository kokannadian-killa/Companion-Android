package com.kokannadian.companion.app.overlay.voice

import android.content.Context
import androidx.annotation.MainThread
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.core.overlay.OverlayHooks

/**
 * Registers [OverlayVoiceSession] as `OverlayHooks.voice`. Actions' `OverlayService` calls [install] in onCreate and
 * [uninstall] in onDestroy (one line each, listed as touchpoints in the PR). Until then `OverlayHooks.voice` stays
 * null and a long-press does nothing.
 *
 * It holds no microphone, recognizer or TTS: the overlay service only launches [PushToTalkActivity]. The app holds
 * SYSTEM_ALERT_WINDOW while the overlay runs, which allows starting that activity from the background.
 */
object OverlayVoiceInstaller {
    private var session: OverlayVoiceSession? = null

    @MainThread
    fun install(context: Context) {
        if (session != null) return
        val app = context.applicationContext
        val created =
            OverlayVoiceSession(
                overlayVisible = OverlayHooks::isOverlayVisible,
                cardPending = {
                    ChatSession
                        .get(app)
                        .controller.state.value.pending != null
                },
                openPushToTalk = { app.startActivity(PushToTalkActivity.intent(app)) },
            )
        session = created
        OverlayHooks.voice = created
    }

    @MainThread
    fun uninstall() {
        val current = session ?: return
        if (OverlayHooks.voice === current) OverlayHooks.voice = null
        session = null
    }
}
