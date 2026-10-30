package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayVoiceHook

/** What a touch sequence on Maya turned out to be. */
sealed interface OverlayGesture {
    data class DragStart(
        val x: Float,
        val y: Float,
    ) : OverlayGesture

    data class DragMove(
        val x: Float,
        val y: Float,
    ) : OverlayGesture

    /** [cancelled] = the system took the touch away (no drop on the × target). */
    data class DragEnd(
        val x: Float,
        val y: Float,
        val cancelled: Boolean = false,
    ) : OverlayGesture

    /** Confirmed single tap (no second tap within the double-tap timeout), like onSingleTapConfirmed. */
    data object SingleTap : OverlayGesture

    /** Second tap within the double-tap timeout, like GestureDetector.onDoubleTap. */
    data object DoubleTap : OverlayGesture

    data object LongPressStart : OverlayGesture

    data object LongPressEnd : OverlayGesture

    /** A long-press that ended without a normal release: dragged, cancelled, hidden, stopped, screen off. */
    data object LongPressCancel : OverlayGesture
}

/**
 * Turns raw touch events (screen px, uptime ms) into [OverlayGesture]s with GestureDetector's semantics:
 * single tap is confirmed only after [doubleTapTimeoutMs]; a second tap within it is a double tap; holding still
 * (within [touchSlopPx]) for [longPressMs] is a long-press; moving past the slop is a drag, which also cancels a
 * long-press in progress. Pure Kotlin so every path is unit-tested; the service feeds it MotionEvents and calls
 * [onTimer] at [nextDeadline] (a single Handler callback, no extra threads).
 */
class OverlayGestureClassifier(
    private val touchSlopPx: Float,
    private val longPressMs: Long = LONG_PRESS_MS,
    private val doubleTapTimeoutMs: Long = DOUBLE_TAP_TIMEOUT_MS,
) {
    private enum class S { IDLE, PRESSED, DRAGGING, LONG_PRESSING }

    private var s = S.IDLE
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var downAt = 0L
    private var secondTap = false
    private var tapUpAt: Long? = null

    val longPressActive: Boolean get() = s == S.LONG_PRESSING
    val dragging: Boolean get() = s == S.DRAGGING

    /** When [onTimer] must next run, or null if nothing is waiting. */
    fun nextDeadline(): Long? =
        when {
            s == S.PRESSED -> downAt + longPressMs
            s == S.IDLE && tapUpAt != null -> tapUpAt!! + doubleTapTimeoutMs
            else -> null
        }

    fun onDown(
        x: Float,
        y: Float,
        t: Long,
    ): List<OverlayGesture> {
        val out = mutableListOf<OverlayGesture>()
        val pending = tapUpAt
        secondTap = pending != null && t - pending <= doubleTapTimeoutMs
        if (pending != null && !secondTap) out += OverlayGesture.SingleTap
        tapUpAt = null
        s = S.PRESSED
        downX = x
        downY = y
        lastX = x
        lastY = y
        downAt = t
        return out
    }

    fun onMove(
        x: Float,
        y: Float,
        t: Long,
    ): List<OverlayGesture> {
        lastX = x
        lastY = y
        val out = onTimer(t).toMutableList()
        val moved = (x - downX) * (x - downX) + (y - downY) * (y - downY) > touchSlopPx * touchSlopPx
        when (s) {
            S.PRESSED ->
                if (moved) {
                    s = S.DRAGGING
                    secondTap = false
                    out += OverlayGesture.DragStart(x, y)
                }
            S.LONG_PRESSING ->
                if (moved) {
                    s = S.DRAGGING
                    out += OverlayGesture.LongPressCancel
                    out += OverlayGesture.DragStart(x, y)
                }
            S.DRAGGING -> out += OverlayGesture.DragMove(x, y)
            S.IDLE -> Unit
        }
        return out
    }

    fun onUp(
        x: Float,
        y: Float,
        t: Long,
    ): List<OverlayGesture> {
        val out = onTimer(t).toMutableList()
        when (s) {
            S.PRESSED ->
                if (secondTap) {
                    out += OverlayGesture.DoubleTap
                } else {
                    tapUpAt = t
                }
            S.DRAGGING -> out += OverlayGesture.DragEnd(x, y)
            S.LONG_PRESSING -> out += OverlayGesture.LongPressEnd
            S.IDLE -> Unit
        }
        s = S.IDLE
        secondTap = false
        return out
    }

    /** Deadlines: start a long-press, or confirm a pending single tap. */
    fun onTimer(t: Long): List<OverlayGesture> {
        if (s == S.PRESSED && t - downAt >= longPressMs) {
            s = S.LONG_PRESSING
            secondTap = false
            return listOf(OverlayGesture.LongPressStart)
        }
        val pending = tapUpAt
        if (s == S.IDLE && pending != null && t - pending >= doubleTapTimeoutMs) {
            tapUpAt = null
            return listOf(OverlayGesture.SingleTap)
        }
        return emptyList()
    }

    /** ACTION_CANCEL, or the overlay is being hidden/stopped/screen off: end whatever is active, drop pending taps. */
    fun cancel(): List<OverlayGesture> {
        val out =
            when (s) {
                S.DRAGGING -> listOf(OverlayGesture.DragEnd(lastX, lastY, cancelled = true))
                S.LONG_PRESSING -> listOf(OverlayGesture.LongPressCancel)
                else -> emptyList()
            }
        s = S.IDLE
        secondTap = false
        tapUpAt = null
        return out
    }

    companion object {
        /** Push-to-talk hold time agreed with Companion Voice. */
        const val LONG_PRESS_MS = 450L

        /** android.view.ViewConfiguration.getDoubleTapTimeout() default. */
        const val DOUBLE_TAP_TIMEOUT_MS = 300L
    }
}

/** The overlay's side of the gestures (implemented by the service). */
interface OverlayGestureActions {
    /** Single tap: play the TAP strip, then bring the chat forward. */
    fun onTap()

    /** Double tap: the small Hide / Stop Maya / Open chat menu. */
    fun onMenu()

    fun onDragStart(
        x: Float,
        y: Float,
    )

    fun onDragMove(
        x: Float,
        y: Float,
    )

    fun onDragEnd(
        x: Float,
        y: Float,
        cancelled: Boolean,
    )

    /** Maya's window on screen right now, for the voice UI to anchor to. */
    fun anchor(): OverlayAnchor

    /**
     * A long-press ended normally while no voice hook was set: open the app's push-to-talk screen
     * ([com.kokannadian.companion.core.overlay.OverlayHooks.ACTION_PUSH_TO_TALK]), which does the recording.
     */
    fun onPushToTalk()
}

/**
 * Routes gestures. Long-press is ONLY push-to-talk through [voice] (it never opens the menu), and only when no approval
 * card is pending: while [approvalPending] a long-press calls nothing at all, so speech can never approve a card.
 * A long-press that started the hook ends with exactly one of onLongPressEnd (release) or onCancel (drag, cancel,
 * [abortVoice]). With no hook set, a long-press released normally calls [OverlayGestureActions.onPushToTalk] (the app's
 * push-to-talk screen) instead; dragged, cancelled or pending ones call nothing.
 */
class OverlayGestureRouter(
    private val actions: OverlayGestureActions,
    private val voice: () -> OverlayVoiceHook?,
    private val approvalPending: () -> Boolean,
) {
    private var activeVoice: OverlayVoiceHook? = null

    /** A long-press is held with no hook set: on release, open the push-to-talk screen. */
    private var fallbackPress = false

    val voiceActive: Boolean get() = activeVoice != null

    fun dispatch(gestures: List<OverlayGesture>) = gestures.forEach(::dispatch)

    fun dispatch(g: OverlayGesture) {
        when (g) {
            OverlayGesture.SingleTap -> actions.onTap()
            OverlayGesture.DoubleTap -> actions.onMenu()
            is OverlayGesture.DragStart -> actions.onDragStart(g.x, g.y)
            is OverlayGesture.DragMove -> actions.onDragMove(g.x, g.y)
            is OverlayGesture.DragEnd -> actions.onDragEnd(g.x, g.y, g.cancelled)
            OverlayGesture.LongPressStart -> {
                if (approvalPending()) return
                val hook = voice()
                if (hook == null) {
                    fallbackPress = true
                    return
                }
                activeVoice = hook
                hook.onLongPressStart(actions.anchor())
            }
            OverlayGesture.LongPressEnd -> {
                val hook = activeVoice
                activeVoice = null
                if (hook != null) {
                    hook.onLongPressEnd()
                } else if (fallbackPress) {
                    fallbackPress = false
                    // An approval card may have appeared while holding: still never route speech then.
                    if (!approvalPending()) actions.onPushToTalk()
                }
            }
            OverlayGesture.LongPressCancel -> abortVoice()
        }
    }

    /** Hidden, stopped, removed or screen off while holding: tell Voice to drop the recording. */
    fun abortVoice() {
        fallbackPress = false
        activeVoice?.onCancel()
        activeVoice = null
    }
}
