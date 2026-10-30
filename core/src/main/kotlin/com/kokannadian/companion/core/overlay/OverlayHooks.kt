package com.kokannadian.companion.core.overlay

import com.kokannadian.companion.core.avatar.AvatarState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where Maya's overlay window is on screen, in screen pixels (top-left origin), so a push-to-talk UI can attach to her.
 */
data class OverlayAnchor(
    val x: Int,
    val y: Int,
    val widthPx: Int,
    val heightPx: Int,
)

/**
 * Push-to-talk hook for the floating overlay (implemented by Companion Voice). All calls arrive on the main thread.
 *
 * - [onLongPressStart]: the finger has been down on Maya for 450 ms without moving past touch slop.
 * - [onLongPressEnd]: that finger lifted (keep what was said).
 * - [onCancel]: drop the session with no transcript. Called when the finger starts dragging after a long-press, on
 *   ACTION_CANCEL, and whenever the overlay is hidden, stopped, removed or the screen turns off while a long-press is
 *   active, so the mic is never left open.
 */
interface OverlayVoiceHook {
    fun onLongPressStart(anchor: OverlayAnchor)

    fun onLongPressEnd()

    fun onCancel()
}

/**
 * What the overlay service implements so [OverlayHooks] can reach it. Calls may come from any thread; the host posts
 * them to the main thread itself.
 */
interface OverlayHost {
    fun showBubble(
        text: String,
        durationMs: Long,
    )

    fun hideBubble()
}

/**
 * Process-wide hooks into the floating Maya overlay (the service lives in :app; this is in :core so :voice can use it).
 *
 * ```
 * OverlayHooks.voice = myPushToTalk            // long-press on Maya -> onLongPressStart / onLongPressEnd / onCancel
 * // every long-press (450 ms) also starts the ACTION_PUSH_TO_TALK activity, which does the recording
 * OverlayHooks.setMood(AvatarState.LISTENING)  // override her pose (LISTENING, THINKING, TALKING, ...)
 * OverlayHooks.setMood(null)                   // hand the pose back to the overlay's own state machine
 * OverlayHooks.showBubble("On it!", 3_000)     // small speech bubble next to her, auto-hides
 * if (OverlayHooks.isOverlayVisible()) …       // or collect OverlayHooks.overlayVisible
 * ```
 * Every member is thread-safe. Bubble calls are a no-op while the overlay isn't showing.
 */
object OverlayHooks {
    /**
     * Activity action for the app's own push-to-talk screen (owned by Companion Voice; that screen is where any
     * recording happens). Every long-press on Maya, once it fires at 450 ms and while no approval card is pending,
     * starts an activity with this action, setPackage(this app) and FLAG_ACTIVITY_NEW_TASK, whether or not a [voice]
     * hook is set (the hook still gets start/end/cancel for mood and UI). Register it on a non-exported activity.
     * If nothing handles it yet she shows "Voice chat isn't ready yet". The overlay service itself never records audio.
     * The value is fixed: Companion Voice matches it.
     */
    const val ACTION_PUSH_TO_TALK = "com.kokannadian.companion.action.PUSH_TO_TALK"

    /** Push-to-talk mood/UI hook; null (default) = a long-press only opens the ACTION_PUSH_TO_TALK screen. */
    @Volatile var voice: OverlayVoiceHook? = null

    @Volatile private var host: OverlayHost? = null

    private val _mood = MutableStateFlow<AvatarState?>(null)

    /** The current mood override, or null when the overlay's state machine picks her pose. */
    val mood: StateFlow<AvatarState?> = _mood.asStateFlow()

    private val _overlayVisible = MutableStateFlow(false)

    /**
     * True only while Maya is actually drawn on screen: false when the overlay is off, hidden from its notification,
     * paused for screen off / lock, or paused because the app's chat is in front.
     */
    val overlayVisible: StateFlow<Boolean> = _overlayVisible.asStateFlow()

    fun isOverlayVisible(): Boolean = _overlayVisible.value

    /**
     * Overrides the overlay's pose with [state] until it is called again. `setMood(null)` hands the pose back to the
     * overlay's own state machine (walk, sit, sleepy, ASKING while an approval is pending). A drag (HELD) and the tap
     * hop still play over an override; it resumes afterwards. LISTENING, THINKING and TALKING are the usual voice
     * moods; any [AvatarState] works.
     */
    fun setMood(state: AvatarState?) {
        _mood.value = state
    }

    /**
     * Shows [text] in a small speech bubble attached to Maya for [durationMs] (wrapped to a few lines, ellipsized
     * beyond that). It follows her while she walks. A new call replaces the current bubble. No-op if the overlay
     * isn't showing.
     */
    fun showBubble(
        text: String,
        durationMs: Long,
    ) {
        if (!isOverlayVisible()) return
        host?.showBubble(text, durationMs)
    }

    /** Hides the bubble now, if one is showing. */
    fun hideBubble() {
        host?.hideBubble()
    }

    /** For the overlay service only: attach while its window exists. */
    fun attachHost(host: OverlayHost) {
        this.host = host
    }

    /** For the overlay service only. Detaches [host] (if it is the attached one) and reports not visible. */
    fun detachHost(host: OverlayHost) {
        if (this.host === host) this.host = null
        _overlayVisible.value = false
    }

    /** For the overlay service only: whether Maya is drawn on screen right now. */
    fun reportVisible(visible: Boolean) {
        _overlayVisible.value = visible
    }
}
