package com.kokannadian.companion.app.overlay.voice

import androidx.annotation.MainThread
import com.kokannadian.companion.core.overlay.OverlayHooks

/**
 * UNUSED: don't call it. Setting `OverlayHooks.voice` would stop the overlay from opening [PushToTalkActivity] (it
 * opens the push-to-talk screen only while no hook is set). Candidate to delete, waiting for Ko's yes.
 */
object OverlayVoiceInstaller {
    private var session: OverlayVoiceSession? = null

    @MainThread
    fun install() {
        if (session != null) return
        val created = OverlayVoiceSession()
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
