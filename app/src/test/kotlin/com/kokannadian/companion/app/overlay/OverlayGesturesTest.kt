package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayVoiceHook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayGesturesTest {
    private val slop = 16f
    private val c = OverlayGestureClassifier(slop)

    private class FakeVoice : OverlayVoiceHook {
        val calls = mutableListOf<String>()

        override fun onLongPressStart(anchor: OverlayAnchor) {
            calls += "start@${anchor.x},${anchor.y},${anchor.widthPx}x${anchor.heightPx}"
        }

        override fun onLongPressEnd() {
            calls += "end"
        }

        override fun onCancel() {
            calls += "cancel"
        }
    }

    private class FakeActions : OverlayGestureActions {
        val calls = mutableListOf<String>()

        override fun onTap() {
            calls += "tap"
        }

        override fun onMenu() {
            calls += "menu"
        }

        override fun onDragStart(
            x: Float,
            y: Float,
        ) {
            calls += "dragStart"
        }

        override fun onDragMove(
            x: Float,
            y: Float,
        ) {
            calls += "dragMove"
        }

        override fun onDragEnd(
            x: Float,
            y: Float,
            cancelled: Boolean,
        ) {
            calls += if (cancelled) "dragCancel" else "dragEnd"
        }

        override fun anchor() = OverlayAnchor(10, 20, 72, 96)

        override fun onPushToTalk() {
            calls += "pushToTalk"
        }
    }

    private val voice = FakeVoice()
    private val actions = FakeActions()
    private var pending = false
    private val router = OverlayGestureRouter(actions, voice = { voice }, approvalPending = { pending })

    private fun feed(g: List<OverlayGesture>) = router.dispatch(g)

    // ---- classifier ----

    @Test fun singleTapIsConfirmedOnlyAfterTheDoubleTapTimeout() {
        assertEquals(emptyList<OverlayGesture>(), c.onDown(100f, 100f, 0))
        assertEquals(emptyList<OverlayGesture>(), c.onUp(102f, 101f, 80))
        assertEquals(80 + OverlayGestureClassifier.DOUBLE_TAP_TIMEOUT_MS, c.nextDeadline())
        assertEquals(emptyList<OverlayGesture>(), c.onTimer(200))
        assertEquals(listOf(OverlayGesture.SingleTap), c.onTimer(380))
        assertEquals(null, c.nextDeadline())
    }

    @Test fun secondTapWithinTimeoutIsADoubleTapAndNoSingleTap() {
        c.onDown(100f, 100f, 0)
        c.onUp(100f, 100f, 60)
        assertEquals(emptyList<OverlayGesture>(), c.onDown(104f, 100f, 200))
        assertEquals(listOf(OverlayGesture.DoubleTap), c.onUp(104f, 100f, 260))
        assertEquals(emptyList<OverlayGesture>(), c.onTimer(2_000))
    }

    @Test fun lateSecondTapConfirmsTheFirstAsSingle() {
        c.onDown(100f, 100f, 0)
        c.onUp(100f, 100f, 60)
        assertEquals(listOf(OverlayGesture.SingleTap), c.onDown(100f, 100f, 500))
    }

    @Test fun holdingStillFor450msIsALongPressAndNoTap() {
        c.onDown(100f, 100f, 0)
        assertEquals(450L, c.nextDeadline())
        assertEquals(emptyList<OverlayGesture>(), c.onTimer(449))
        assertEquals(emptyList<OverlayGesture>(), c.onMove(100f + slop - 1, 100f, 300)) // within slop: still a press
        assertEquals(listOf(OverlayGesture.LongPressStart), c.onTimer(450))
        assertTrue(c.longPressActive)
        assertEquals(listOf(OverlayGesture.LongPressEnd), c.onUp(100f, 100f, 1_500))
        assertEquals(emptyList<OverlayGesture>(), c.onTimer(5_000))
    }

    @Test fun movingPastSlopIsADrag() {
        c.onDown(100f, 100f, 0)
        assertEquals(listOf(OverlayGesture.DragStart(140f, 100f)), c.onMove(140f, 100f, 50))
        assertEquals(listOf(OverlayGesture.DragMove(200f, 120f)), c.onMove(200f, 120f, 600)) // no long-press once dragging
        assertEquals(listOf(OverlayGesture.DragEnd(220f, 130f)), c.onUp(220f, 130f, 700))
    }

    @Test fun draggingAfterALongPressCancelsIt() {
        c.onDown(100f, 100f, 0)
        c.onTimer(450)
        assertEquals(listOf(OverlayGesture.LongPressCancel, OverlayGesture.DragStart(150f, 100f)), c.onMove(150f, 100f, 600))
    }

    @Test fun cancelEndsWhateverIsActive() {
        c.onDown(100f, 100f, 0)
        c.onTimer(450)
        assertEquals(listOf(OverlayGesture.LongPressCancel), c.cancel())
        c.onDown(100f, 100f, 1_000)
        c.onMove(200f, 100f, 1_050)
        assertEquals(listOf(OverlayGesture.DragEnd(200f, 100f, cancelled = true)), c.cancel())
        c.onDown(100f, 100f, 2_000)
        c.onUp(100f, 100f, 2_050)
        c.cancel()
        assertEquals(emptyList<OverlayGesture>(), c.onTimer(3_000)) // pending tap dropped
    }

    // ---- router ----

    @Test fun singleTapPlaysTapAndOpensChat() {
        feed(listOf(OverlayGesture.SingleTap))
        assertEquals(listOf("tap"), actions.calls)
        assertTrue(voice.calls.isEmpty())
    }

    @Test fun doubleTapOpensTheMenu() {
        c.onDown(100f, 100f, 0)
        feed(c.onUp(100f, 100f, 50))
        feed(c.onDown(100f, 100f, 150))
        feed(c.onUp(100f, 100f, 200))
        feed(c.onTimer(1_000))
        assertEquals(listOf("menu"), actions.calls)
        assertTrue(voice.calls.isEmpty())
    }

    @Test fun longPressCallsTheVoiceHookAndDoesNotOpenTheMenu() {
        feed(c.onDown(100f, 100f, 0))
        feed(c.onTimer(450))
        assertEquals(listOf("start@10,20,72x96"), voice.calls)
        assertTrue(router.voiceActive)
        feed(c.onUp(100f, 100f, 2_000))
        feed(c.onTimer(5_000))
        assertEquals(listOf("start@10,20,72x96", "end"), voice.calls)
        assertEquals(listOf("pushToTalk"), actions.calls) // the app's push-to-talk screen; no menu, no tap
        assertFalse(router.voiceActive)
    }

    @Test fun longPressDuringAPendingApprovalDoesNothing() {
        pending = true
        feed(c.onDown(100f, 100f, 0))
        feed(c.onTimer(450))
        feed(c.onUp(100f, 100f, 2_000))
        feed(c.onTimer(5_000))
        router.abortVoice()
        assertTrue(voice.calls.isEmpty())
        assertTrue(actions.calls.isEmpty())
    }

    @Test fun approvalArrivingMidPressStillEndsTheSessionCleanly() {
        feed(c.onDown(100f, 100f, 0))
        feed(c.onTimer(450))
        pending = true
        feed(c.onUp(100f, 100f, 1_000))
        assertEquals(listOf("start@10,20,72x96", "end"), voice.calls)
    }

    @Test fun dragAfterLongPressCallsOnCancelThenDrags() {
        feed(c.onDown(100f, 100f, 0))
        feed(c.onTimer(450))
        feed(c.onMove(160f, 100f, 600))
        feed(c.onUp(170f, 100f, 700))
        assertEquals(listOf("start@10,20,72x96", "cancel"), voice.calls)
        assertEquals(listOf("pushToTalk", "dragStart", "dragEnd"), actions.calls)
    }

    @Test fun abortWhileHoldingCallsOnCancelOnce() {
        feed(c.onDown(100f, 100f, 0))
        feed(c.onTimer(450))
        feed(c.cancel()) // hidden / screen off: the service cancels the classifier, then aborts voice
        router.abortVoice()
        assertEquals(listOf("start@10,20,72x96", "cancel"), voice.calls)
    }

    @Test fun abortWithNoLongPressDoesNothing() {
        router.abortVoice()
        assertTrue(voice.calls.isEmpty())
    }

    // ---- push-to-talk screen: always opened when the long-press fires, hook or not ----

    @Test fun longPressOpensPushToTalkTheMomentItFiresWithTheHookStartedFirst() {
        val order = mutableListOf<String>()
        val r =
            OverlayGestureRouter(
                object : OverlayGestureActions by actions {
                    override fun onPushToTalk() {
                        order += "pushToTalk"
                    }
                },
                voice = {
                    object : OverlayVoiceHook {
                        override fun onLongPressStart(anchor: OverlayAnchor) {
                            order += "start"
                        }

                        override fun onLongPressEnd() {
                            order += "end"
                        }

                        override fun onCancel() {
                            order += "cancel"
                        }
                    }
                },
                approvalPending = { pending },
            )
        r.dispatch(c.onDown(100f, 100f, 0))
        r.dispatch(c.onTimer(449))
        assertTrue(order.isEmpty())
        r.dispatch(c.onTimer(450))
        assertEquals(listOf("start", "pushToTalk"), order)
        r.dispatch(c.onUp(100f, 100f, 1_500))
        assertEquals(listOf("start", "pushToTalk", "end"), order)
    }

    private var hook: OverlayVoiceHook? = null
    private val noHook = OverlayGestureRouter(actions, voice = { hook }, approvalPending = { pending })

    @Test fun noHookLongPressStillOpensPushToTalkOnce() {
        noHook.dispatch(c.onDown(100f, 100f, 0))
        noHook.dispatch(c.onTimer(450))
        assertEquals(listOf("pushToTalk"), actions.calls) // at 450 ms, not on release
        noHook.dispatch(c.onUp(100f, 100f, 1_500))
        noHook.dispatch(c.onTimer(5_000))
        assertEquals(listOf("pushToTalk"), actions.calls) // no menu, no tap, no second open
        assertFalse(noHook.voiceActive)
    }

    @Test fun noHookLongPressWhilePendingDoesNothing() {
        pending = true
        noHook.dispatch(c.onDown(100f, 100f, 0))
        noHook.dispatch(c.onTimer(450))
        noHook.dispatch(c.onUp(100f, 100f, 1_500))
        assertTrue(actions.calls.isEmpty())
    }

    @Test fun pendingApprovalBlocksBothTheScreenAndTheHook() {
        hook = voice
        pending = true
        noHook.dispatch(c.onDown(100f, 100f, 0))
        noHook.dispatch(c.onTimer(450))
        noHook.dispatch(c.onUp(100f, 100f, 1_500))
        assertTrue(actions.calls.isEmpty())
        assertTrue(voice.calls.isEmpty())
    }

    @Test fun noHookDraggedOrAbortedLongPressCallsNothingFurther() {
        noHook.dispatch(c.onDown(100f, 100f, 0))
        noHook.dispatch(c.onTimer(450))
        noHook.dispatch(c.onMove(160f, 100f, 600))
        noHook.dispatch(c.onUp(170f, 100f, 700))
        assertEquals(listOf("pushToTalk", "dragStart", "dragEnd"), actions.calls)
        actions.calls.clear()
        noHook.dispatch(c.onDown(100f, 100f, 2_000))
        noHook.dispatch(c.onTimer(2_450))
        noHook.dispatch(c.cancel())
        noHook.abortVoice() // hidden / screen off mid-press
        noHook.dispatch(OverlayGesture.LongPressEnd) // a stray end after the abort
        assertEquals(listOf("pushToTalk"), actions.calls)
    }

    @Test fun aHookSetLaterGetsStartAndEndAndTheScreenStillOpens() {
        hook = voice
        noHook.dispatch(c.onDown(100f, 100f, 0))
        noHook.dispatch(c.onTimer(450))
        noHook.dispatch(c.onUp(100f, 100f, 1_500))
        assertEquals(listOf("start@10,20,72x96", "end"), voice.calls)
        assertEquals(listOf("pushToTalk"), actions.calls)
    }
}
