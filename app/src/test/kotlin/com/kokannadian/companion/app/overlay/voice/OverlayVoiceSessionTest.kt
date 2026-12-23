package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.overlay.OverlayVoiceHook

import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.MicForeground
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.PushToTalkRecognizer
import com.kokannadian.companion.voice.RecognizerAvailability
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OverlayVoiceSessionTest {
    /** Push-to-talk recognizer: listens until released ([stopListening]) or cancelled. */
    private class FakeRecognizer : PushToTalkRecognizer {
        var listens = 0
        var cancels = 0
        var heard: String? = "set a timer for ten minutes"
        private var current: CompletableDeferred<String?>? = null
        override val partialTranscript: StateFlow<String> = MutableStateFlow("")
        val open get() = current?.isActive == true

        override suspend fun listenOnce(): String? {
            listens++
            return CompletableDeferred<String?>().also { current = it }.await()
        }

        override fun stopListening() {
            current?.complete(heard)
        }

        override fun cancel() {
            cancels++
            current?.complete(null)
        }
    }

    private class FakeSpeaker : SpeechSynthesizer {
        val spoken = mutableListOf<String>()
        var stops = 0
        private var current: CompletableDeferred<Unit>? = null

        override suspend fun speak(text: String) {
            spoken += text
            CompletableDeferred<Unit>().also { current = it }.await()
        }

        fun finish() = current?.complete(Unit)

        override fun stop() {
            stops++
            current?.complete(Unit)
        }
    }

    private class FakeForeground : MicForeground {
        var allow = true
        var gate: CompletableDeferred<Unit>? = null
        var starts = 0
        var stops = 0
        var running = false
        val stopButton = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        override val stopRequests get() = stopButton

        override suspend fun start(): Boolean {
            starts++
            gate?.await()
            running = allow
            return allow
        }

        override fun stop() {
            stops++
            running = false
        }
    }

    private class FakeSurface : OverlaySurface {
        override val overlayVisible = MutableStateFlow(true)
        val moods = mutableListOf<AvatarState?>()
        val bubbles = mutableListOf<String>()
        var hides = 0

        override fun setMood(state: AvatarState?) {
            moods += state
        }

        override fun showBubble(
            text: String,
            durationMs: Long,
        ) {
            bubbles += text
        }

        override fun hideBubble() {
            hides++
        }
    }

    private val recognizer = FakeRecognizer()
    private val speaker = FakeSpeaker()
    private val foreground = FakeForeground()
    private val surface = FakeSurface()
    private val chat = MutableStateFlow(ChatUiState(messages = listOf(UiMessage(1, false, "Earlier reply"))))
    private val sent = mutableListOf<String>()
    private var decision = SendGate.Decision.SEND
    private var replyText: String? = "Timer set for ten minutes."
    private var micGranted = true
    private var permissionScreens = 0
    private val anchor = OverlayAnchor(10, 20, 96, 96)

    /** Stands in for ChatSession.submit: gate first, then (on SEND) the user line and Maya's reply. */
    private fun submit(
        text: String,
        onDecision: (SendGate.Decision) -> Unit,
    ) {
        sent += text
        onDecision(decision)
        if (decision != SendGate.Decision.SEND) return
        chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, true, text)) }
        replyText?.let { reply -> chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, false, reply)) } }
    }

    private fun TestScope.session(
        speakReplies: Boolean = true,
        allowOnline: Boolean = false,
        speechInput: RecognizerAvailability = RecognizerAvailability.ON_DEVICE_ONLY,
    ): Pair<VoiceController, OverlayVoiceSession> {
        val voice =
            VoiceController(
                speaker,
                recognizer,
                backgroundScope,
                hasMicPermission = { micGranted },
                speechInput = { speechInput },
            )
        voice.applySettings(VoiceSettings(speakReplies = speakReplies, allowOnlineRecognition = allowOnline))
        val s =
            OverlayVoiceSession(
                voice = voice,
                chat = chat,
                submit = ::submit,
                foreground = foreground,
                surface = surface,
                hasMicPermission = { micGranted },
                openMicPermission = { permissionScreens++ },
                scope = backgroundScope,
            )
        return voice to s
    }

    private fun assertNothingStarted() {
        assertEquals(0, foreground.starts)
        assertEquals(0, recognizer.listens)
        assertTrue(sent.isEmpty())
    }

    // --- state machine, FGS and gate -----------------------------------------------------------------------------

    @Test fun longPressListensThenSendsThroughGateAndSpeaksReply() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, s) = session()

            s.onLongPressStart(anchor)
            assertEquals(1, foreground.starts)
            assertTrue("service runs while listening", foreground.running)
            assertEquals(OverlayVoiceState.LISTENING, s.state.value)
            assertEquals(MicState.LISTENING, voice.micState.value)
            assertEquals(listOf<AvatarState?>(AvatarState.LISTENING), surface.moods)

            s.onLongPressEnd()
            assertEquals(listOf("set a timer for ten minutes"), sent)
            assertFalse("service stops as soon as the mic closes", foreground.running)
            assertEquals(1, foreground.stops)
            assertEquals(OverlayVoiceState.REPLYING, s.state.value)
            assertEquals(listOf("Timer set for ten minutes."), surface.bubbles)
            assertEquals(listOf("Timer set for ten minutes."), speaker.spoken)
            assertEquals(AvatarState.TALKING, surface.moods.last())

            speaker.finish()
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
            assertEquals(
                listOf(AvatarState.LISTENING, AvatarState.THINKING, AvatarState.TALKING, null),
                surface.moods,
            )
            assertFalse("mood is handed back with null, never IDLE", AvatarState.IDLE in surface.moods)
            assertEquals("no auto-restart after a reply", 1, recognizer.listens)
        }

    @Test fun serviceStartsBeforeMicAndReleaseWhileStartingNeverOpensMic() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            foreground.gate = CompletableDeferred()

            s.onLongPressStart(anchor)
            assertEquals(OverlayVoiceState.STARTING, s.state.value)
            assertEquals("mic waits for the service", 0, recognizer.listens)

            s.onLongPressEnd()
            foreground.gate!!.complete(Unit)
            runCurrent()
            assertEquals(0, recognizer.listens)
            assertFalse(foreground.running)
            assertEquals(1, foreground.stops)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
            assertEquals(null, surface.moods.last())
            assertTrue(sent.isEmpty())
        }

    @Test fun cancelWhileStartingStopsService() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            foreground.gate = CompletableDeferred()
            s.onLongPressStart(anchor)
            s.onCancel()
            foreground.gate!!.complete(Unit)
            runCurrent()
            assertEquals(0, recognizer.listens)
            assertTrue(foreground.stops >= 1)
            assertFalse(foreground.running)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
        }

    @Test fun cancelWhileListeningSendsNothingAndStopsService() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, s) = session()
            s.onLongPressStart(anchor)
            s.onCancel() // drag after long-press, ACTION_CANCEL, screen off...
            assertEquals(1, recognizer.cancels)
            assertEquals(MicState.IDLE, voice.micState.value)
            assertFalse(foreground.running)
            assertTrue(sent.isEmpty())
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
            assertEquals(null, surface.moods.last())
        }

    @Test fun overlayHiddenWhileListeningCancels() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.onLongPressStart(anchor)
            surface.overlayVisible.value = false
            assertFalse(recognizer.open)
            assertFalse(foreground.running)
            assertTrue(sent.isEmpty())
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
        }

    @Test fun notificationStopCancels() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.onLongPressStart(anchor)
            foreground.stopButton.tryEmit(Unit)
            assertFalse(recognizer.open)
            assertFalse(foreground.running)
            assertTrue(sent.isEmpty())
        }

    @Test fun refusedServiceNeverOpensMicAndExplains() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            foreground.allow = false
            s.onLongPressStart(anchor)
            assertEquals(1, foreground.starts)
            assertEquals(0, recognizer.listens)
            assertEquals(listOf(OverlayVoiceSession.FOREGROUND_REFUSED), surface.bubbles)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
            assertEquals(null, surface.moods.last())
        }

    @Test fun nothingHeardSaysSoAfterGrace() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            recognizer.heard = null
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            assertFalse(foreground.running)
            assertEquals(OverlayVoiceState.THINKING, s.state.value)
            advanceTimeBy(OverlayVoiceSession.NO_TRANSCRIPT_GRACE_MILLIS + 1)
            assertEquals(listOf(OverlayVoiceSession.DIDNT_CATCH), surface.bubbles)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
            assertTrue(sent.isEmpty())
        }

    @Test fun speakRepliesOffShowsBubbleOnly() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session(speakReplies = false)
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            assertEquals(listOf("Timer set for ten minutes."), surface.bubbles)
            assertTrue(speaker.spoken.isEmpty())
            assertFalse(AvatarState.TALKING in surface.moods)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
            assertEquals(null, surface.moods.last())
        }

    @Test fun newPressStopsHerTalking() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            assertEquals(OverlayVoiceState.REPLYING, s.state.value)
            s.onLongPressStart(anchor)
            assertTrue(speaker.stops >= 1)
            assertEquals(OverlayVoiceState.LISTENING, s.state.value)
            assertEquals(2, recognizer.listens)
        }

    @Test fun paywallSendsNothingAndExplains() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            decision = SendGate.Decision.PAYWALL
            val before = chat.value
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            assertEquals("went through the gate", 1, sent.size)
            assertEquals(before, chat.value)
            assertEquals(listOf(OverlayVoiceSession.PAYWALL), surface.bubbles)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
        }

    @Test fun replyWithCardSaysToTapForIt() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            replyText = null
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            chat.update {
                it.copy(
                    messages = it.messages + UiMessage(99, false, "I can set that alarm."),
                    pending = PendingAction.Confirm("set_alarm", "{}", "Set alarm for 7:00?"),
                )
            }
            assertEquals(listOf("I can set that alarm.\n${OverlayVoiceSession.CARD_WAITING}"), surface.bubbles)
            assertEquals("the card stays tap-only: nothing else is sent", 1, sent.size)
        }

    // --- gesture-only, visibility, pending card -------------------------------------------------------------------

    @Test fun micNeverStartsWithoutTheGesture() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = session()
            chat.update { it.copy(messages = it.messages + UiMessage(5, false, "A new reply typed elsewhere")) }
            voice.refreshSpeechInput()
            surface.overlayVisible.value = false
            surface.overlayVisible.value = true
            runCurrent()
            assertNothingStarted()
            assertTrue(surface.moods.isEmpty())
        }

    @Test fun invisibleOverlayRefusesToListen() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            surface.overlayVisible.value = false
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            assertNothingStarted()
            assertTrue(surface.moods.isEmpty())
            assertTrue(surface.bubbles.isEmpty())
        }

    @Test fun pressWithPendingCardIsSilentNoop() =
        runTest(UnconfinedTestDispatcher()) {
            chat.update { it.copy(pending = PendingAction.Confirm("set_alarm", "{}", "Set alarm?")) }
            val (_, s) = session()
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            assertNothingStarted()
            assertTrue(surface.moods.isEmpty())
            assertTrue(surface.bubbles.isEmpty())
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
        }

    @Test fun transcriptIsDroppedIfCardAppearsWhileListening() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.onLongPressStart(anchor)
            chat.update { it.copy(pending = PendingAction.Confirm("set_alarm", "{}", "Set alarm?")) }
            s.onLongPressEnd()
            assertTrue("speech never answers a card", sent.isEmpty())
            assertTrue(surface.bubbles.isEmpty())
            assertFalse(foreground.running)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
        }

    // --- permission and online recognition -------------------------------------------------------------------------

    @Test fun missingPermissionOpensPermissionScreenAndNeverListens() =
        runTest(UnconfinedTestDispatcher()) {
            micGranted = false
            val (_, s) = session()
            s.onLongPressStart(anchor)
            s.onLongPressEnd()
            assertNothingStarted()
            assertEquals(1, permissionScreens)
            assertEquals(listOf(OverlayVoiceSession.NEEDS_PERMISSION), surface.bubbles)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)

            micGranted = true // granting doesn't start listening by itself
            runCurrent()
            assertEquals(0, recognizer.listens)
        }

    @Test fun permissionRevokedWhileServiceStartsStillNeverListens() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            foreground.gate = CompletableDeferred()
            s.onLongPressStart(anchor)
            micGranted = false
            foreground.gate!!.complete(Unit)
            runCurrent()
            assertEquals(0, recognizer.listens)
            assertFalse(foreground.running)
            assertEquals(1, permissionScreens)
            assertEquals(OverlayVoiceState.IDLE, s.state.value)
        }

    @Test fun onlineRecognitionOffNeverStartsAndExplains() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session(allowOnline = false, speechInput = RecognizerAvailability(onDevice = false, online = true))
            s.onLongPressStart(anchor)
            assertNothingStarted()
            assertEquals(listOf(MicUnavailableReason.ONLINE_RECOGNITION_OFF.userMessage), surface.bubbles)
            assertEquals(0, permissionScreens)
        }

    @Test fun onlineRecognitionOptInListens() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session(allowOnline = true, speechInput = RecognizerAvailability(onDevice = false, online = true))
            s.onLongPressStart(anchor)
            assertEquals(OverlayVoiceState.LISTENING, s.state.value)
            assertEquals(1, recognizer.listens)
        }

    @Test fun closeStopsEverythingAndHandsMoodBack() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.onLongPressStart(anchor)
            s.close()
            assertFalse(recognizer.open)
            assertFalse(foreground.running)
            assertEquals(null, surface.moods.last())
            assertTrue(sent.isEmpty())
        }
}
