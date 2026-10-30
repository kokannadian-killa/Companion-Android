package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayVoiceHook

/**
 * A no-op `OverlayVoiceHook`. **It never opens the microphone and doesn't launch anything.**
 *
 * The overlay itself opens [PushToTalkActivity] after a long-press, with the action
 * [PushToTalkActivity.ACTION_PUSH_TO_TALK] (Actions' `OverlayHooks.ACTION_PUSH_TO_TALK`), package-scoped, with
 * FLAG_ACTIVITY_NEW_TASK. It does that only while **no** hook is set, so Voice ships no hook: [OverlayVoiceInstaller]
 * is not called anywhere. This class is UNUSED and kept only as a candidate to delete, waiting for Ko's yes.
 */
class OverlayVoiceSession : OverlayVoiceHook {
    override fun onLongPressStart(anchor: OverlayAnchor) = Unit

    override fun onLongPressEnd() = Unit

    override fun onCancel() = Unit
}
