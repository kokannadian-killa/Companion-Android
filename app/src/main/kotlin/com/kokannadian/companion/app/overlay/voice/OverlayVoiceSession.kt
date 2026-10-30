package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayVoiceHook

/**
 * The overlay's push-to-talk hook (`OverlayHooks.voice`). **It never opens the microphone.** A long-press on Maya
 * only opens [PushToTalkActivity], where the user holds a big button to talk. Recording happens only there, while
 * that activity is visible, so the overlay keeps its single `specialUse` foreground service and needs no
 * microphone FGS type.
 *
 * - The press is ignored unless the overlay reports itself visible.
 * - With an approval card pending the overlay doesn't call the hook. If it ever did, this is a silent no-op.
 * - [onLongPressEnd] / [onCancel] do nothing: the launch is immediate, and the activity owns press and release.
 *
 * Called on the main thread (Actions' contract).
 */
class OverlayVoiceSession(
    private val overlayVisible: () -> Boolean,
    private val cardPending: () -> Boolean,
    private val openPushToTalk: () -> Unit,
) : OverlayVoiceHook {
    override fun onLongPressStart(anchor: OverlayAnchor) {
        if (!overlayVisible()) return
        if (cardPending()) return // defensive: Actions doesn't call us with a card pending; no bubble
        openPushToTalk()
    }

    override fun onLongPressEnd() = Unit

    override fun onCancel() = Unit
}
