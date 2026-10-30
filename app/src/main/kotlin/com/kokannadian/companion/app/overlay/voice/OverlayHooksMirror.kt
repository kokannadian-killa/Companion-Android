package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.avatar.AvatarState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// TEMPORARY MIRROR of Actions' overlay hooks (`com.kokannadian.companion.core.overlay`, feature/overlay-and-approvals,
// not merged yet). Same names and signatures, only the members push-to-talk uses. When their PR lands: delete this file
// and import `com.kokannadian.companion.core.overlay.{OverlayAnchor, OverlayHooks, OverlayVoiceHook}` in
// OverlayVoiceSession.kt and OverlayVoiceInstaller.kt. Nothing else changes.

/** Where Maya's overlay window is on screen, in screen pixels (top-left origin). */
data class OverlayAnchor(
    val x: Int,
    val y: Int,
    val widthPx: Int,
    val heightPx: Int,
)

/**
 * Push-to-talk hook the overlay calls on the main thread: [onLongPressStart] after 450 ms down without moving,
 * [onLongPressEnd] when that finger lifts, [onCancel] on drag-after-long-press, ACTION_CANCEL, hide, stop, removal or
 * screen off. Not called at all while an approval card is pending.
 */
interface OverlayVoiceHook {
    fun onLongPressStart(anchor: OverlayAnchor)

    fun onLongPressEnd()

    fun onCancel()
}

/** Mirror of `core.overlay.OverlayHooks`. Until Actions' service exists nothing reads it, so a long-press can't reach us. */
object OverlayHooks {
    @Volatile var voice: OverlayVoiceHook? = null

    private val _mood = MutableStateFlow<AvatarState?>(null)
    val mood: StateFlow<AvatarState?> = _mood.asStateFlow()

    private val _overlayVisible = MutableStateFlow(false)
    val overlayVisible: StateFlow<Boolean> = _overlayVisible.asStateFlow()

    fun isOverlayVisible(): Boolean = _overlayVisible.value

    fun setMood(state: AvatarState?) {
        _mood.value = state
    }

    @Suppress("UNUSED_PARAMETER")
    fun showBubble(
        text: String,
        durationMs: Long,
    ) {
        // Rendered by Actions' OverlayService; no-op in the mirror.
    }

    fun hideBubble() {}
}
