package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.app.testsupport.WorkingTtsEngine
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.PushToTalkRecognizer
import com.kokannadian.companion.voice.RecognizerAvailability
import com.kokannadian.companion.voice.RecoverableTtsEngine
import com.kokannadian.companion.voice.SpeechOutputMonitor
import com.kokannadian.companion.voice.SpeechOutputUnavailable
import com.kokannadian.companion.voice.SystemSpeechOutput
import com.kokannadian.companion.voice.TtsInitResult
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hold-to-talk on PushToTalkActivity: the only place overlay push-to-talk opens the mic. */
@OptIn(ExperimentalCoroutinesApi::class)
class PushToTalkSessionTest {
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

    private val recognizer = FakeRecognizer()
    private val speaker = FakeSpeaker()
    private val chat = MutableStateFlow(ChatUiState(messages = listOf(UiMessage(1, false, "Earlier reply"))))
    private val sent = mutableListOf<String>()
    private var decision = SendGate.Decision.SEND
    private var replyText: String? = "Timer set for ten minutes."
    private var micGranted = true
    private var permissionRequests = 0
    private var gatePassed = true
    private var gateRequests = 0

    /** What ChatSession.submit adds before Maya's reply (the R2 AI notice) or instead of it (the R10 crisis card). */
    private var cardBeforeReply: SystemCard? = null
    private var crisisTurn = false

    /** Stands in for ChatSession.submit: gate first, then (on SEND) the user line and Maya's reply. */
    private fun submit(
        text: String,
        onDecision: (SendGate.Decision) -> Unit,
    ) {
        sent += text
        onDecision(decision)
        if (decision != SendGate.Decision.SEND) return
        cardBeforeReply?.let { card -> chat.update { it.copy(messages = it.messages + systemCard(it.messages.size + 1L, card)) } }
        chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, true, text)) }
        if (crisisTurn) {
            chat.update { it.copy(messages = it.messages + systemCard(it.messages.size + 1L, SystemCard.CRISIS)) }
            return
        }
        replyText?.let { reply -> chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, false, reply)) } }
    }

    private fun TestScope.session(
        speakReplies: Boolean = true,
        allowOnline: Boolean = false,
        speechInput: RecognizerAvailability = RecognizerAvailability.ON_DEVICE_ONLY,
        speechOutput: SpeechOutputMonitor? = null,
        hasMicrophone: Boolean = true,
    ): Pair<VoiceController, PushToTalkSession> {
        val voice =
            VoiceController(
                speaker,
                recognizer,
                backgroundScope,
                hasMicPermission = { micGranted },
                speechInput = { speechInput },
                speechOutput = speechOutput,
                hasMicrophone = hasMicrophone,
            )
        voice.applySettings(VoiceSettings(speakReplies = speakReplies, allowOnlineRecognition = allowOnline))
        val s =
            PushToTalkSession(
                voice = voice,
                chat = chat,
                submit = ::submit,
                hasMicPermission = { micGranted },
                requestMicPermission = { permissionRequests++ },
                scope = backgroundScope,
                gatePassed = { gatePassed },
                onGateRequired = { gateRequests++ },
            )
        return voice to s
    }

    private fun assertNothingStarted() {
        assertEquals(0, recognizer.listens)
        assertTrue(sent.isEmpty())
    }

    @Test fun holdListensReleaseSendsThroughGateAndShowsAndSpeaksReply() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, s) = session()
            s.press()
            assertEquals(PushToTalkState.LISTENING, s.state.value)
            assertEquals(MicState.LISTENING, voice.micState.value)

            s.release()
            assertEquals(listOf("set a timer for ten minutes"), sent)
            assertEquals(PushToTalkState.REPLYING, s.state.value)
            assertEquals("Timer set for ten minutes.", s.reply.value)
            assertEquals(listOf("Timer set for ten minutes."), speaker.spoken)

            speaker.finish()
            assertEquals(PushToTalkState.IDLE, s.state.value)
            assertEquals("the reply stays on screen", "Timer set for ten minutes.", s.reply.value)
            assertEquals("no auto-restart after a reply", 1, recognizer.listens)
        }

    @Test fun cancelWhileListeningSendsNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, s) = session()
            s.press()
            s.cancel() // Cancel button, drag off the button, or onStop
            assertEquals(1, recognizer.cancels)
            assertEquals(MicState.IDLE, voice.micState.value)
            assertTrue(sent.isEmpty())
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun cancelAfterSendingIgnoresTheReplyHere() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            replyText = null
            s.press()
            s.release()
            assertEquals(1, sent.size)
            s.cancel()
            chat.update { it.copy(messages = it.messages + UiMessage(50, false, "Late reply")) }
            assertNull(s.reply.value)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun nothingHeardSaysSoAfterGrace() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            recognizer.heard = null
            s.press()
            s.release()
            assertEquals(PushToTalkState.THINKING, s.state.value)
            advanceTimeBy(PushToTalkSession.NO_TRANSCRIPT_GRACE_MILLIS + 1)
            assertEquals(PushToTalkSession.DIDNT_CATCH, s.notice.value)
            assertEquals(PushToTalkState.IDLE, s.state.value)
            assertTrue(sent.isEmpty())
        }

    @Test fun speakRepliesOffShowsTheReplyOnly() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session(speakReplies = false)
            s.press()
            s.release()
            assertEquals("Timer set for ten minutes.", s.reply.value)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun newPressStopsHerTalking() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.press()
            s.release()
            assertEquals(PushToTalkState.REPLYING, s.state.value)
            s.press()
            assertTrue(speaker.stops >= 1)
            assertEquals(PushToTalkState.LISTENING, s.state.value)
            assertEquals(2, recognizer.listens)
        }

    @Test fun paywallSendsNothingAndExplains() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            decision = SendGate.Decision.PAYWALL
            val before = chat.value
            s.press()
            s.release()
            assertEquals("went through the gate", 1, sent.size)
            assertEquals(before, chat.value)
            assertEquals(PushToTalkSession.PAYWALL, s.notice.value)
            assertTrue(s.openChatSuggested.value)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun modelNotReadySendsNothingAndExplains() =
        runTest(UnconfinedTestDispatcher()) {
            // Native build, model not loaded (ChatSubmitPolicy): nothing is sent, Echo never answers, and the user is told.
            val (_, s) = session()
            decision = SendGate.Decision.MODEL_NOT_READY
            val before = chat.value
            s.press()
            s.release()
            assertEquals("went through the gate", 1, sent.size)
            assertEquals(before, chat.value)
            assertEquals(PushToTalkSession.MODEL_NOT_READY, s.notice.value)
            assertTrue(s.openChatSuggested.value)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun replyWithCardPointsToChat() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            replyText = null
            s.press()
            s.release()
            chat.update {
                it.copy(
                    messages = it.messages + UiMessage(99, false, "I can set that alarm."),
                    pending = PendingAction.Confirm("set_alarm", "{}", "Set alarm for 7:00?", CallOrigin.MODEL),
                )
            }
            assertEquals("I can set that alarm.\n${PushToTalkSession.CARD_WAITING}", s.reply.value)
            assertTrue(s.openChatSuggested.value)
            assertEquals("the card stays tap-only: nothing else is sent", 1, sent.size)
        }

    // The chat no longer adds a bubble for the approval ask (it's only on the card): the overlay shows and speaks
    // the card's prompt instead of waiting for a bubble that never comes.
    @Test fun cardWithoutABubbleShowsAndSpeaksThePrompt() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            replyText = null
            s.press()
            s.release()
            val card = PendingAction.Confirm("start_timer", "{}", "Want me to start a 10-minute timer? Tap Allow.", CallOrigin.MODEL)
            chat.update { it.copy(pending = card) }
            assertEquals("Want me to start a 10-minute timer? Tap Allow.\n${PushToTalkSession.CARD_WAITING}", s.reply.value)
            assertEquals(listOf("Want me to start a 10-minute timer? Tap Allow."), speaker.spoken)
            assertTrue(s.openChatSuggested.value)
            assertEquals("the card stays tap-only: nothing else is sent", 1, sent.size)
        }

    @Test fun micNeverStartsWithoutAPress() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = session()
            chat.update { it.copy(messages = it.messages + UiMessage(5, false, "A new reply typed elsewhere")) }
            voice.refreshSpeechInput()
            runCurrent()
            assertNothingStarted()
        }

    @Test fun transcriptIsDroppedIfCardAppearsWhileListening() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.press()
            chat.update { it.copy(pending = PendingAction.Confirm("set_alarm", "{}", "Set alarm?", CallOrigin.MODEL)) }
            s.release()
            assertTrue("speech never answers a card", sent.isEmpty())
            assertEquals(PushToTalkSession.CARD_WAITING, s.notice.value)
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun missingPermissionAsksAndNeverListensAndGrantDoesNotListen() =
        runTest(UnconfinedTestDispatcher()) {
            micGranted = false
            val (_, s) = session()
            s.press()
            s.release()
            assertNothingStarted()
            assertEquals(1, permissionRequests)
            assertEquals(PushToTalkSession.NEEDS_PERMISSION, s.notice.value)
            assertEquals(PushToTalkState.IDLE, s.state.value)

            micGranted = true
            s.onMicPermissionResult(granted = true, canAskAgain = true)
            runCurrent()
            assertEquals("granting doesn't start listening by itself", 0, recognizer.listens)
            assertEquals(PushToTalkSession.PERMISSION_GRANTED, s.notice.value)
            assertFalse(s.permissionBlocked.value)
        }

    @Test fun permanentlyDeniedPointsToAppInfo() =
        runTest(UnconfinedTestDispatcher()) {
            micGranted = false
            val (_, s) = session()
            s.press()
            s.onMicPermissionResult(granted = false, canAskAgain = false)
            assertEquals(PushToTalkSession.PERMISSION_BLOCKED, s.notice.value)
            assertTrue(s.permissionBlocked.value)
            assertNothingStarted()
        }

    @Test fun onlineRecognitionOffNeverStartsAndExplains() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session(allowOnline = false, speechInput = RecognizerAvailability(onDevice = false, online = true))
            s.press()
            assertNothingStarted()
            assertEquals(MicUnavailableReason.ONLINE_RECOGNITION_OFF.userMessage, s.notice.value)
            assertEquals(0, permissionRequests)
        }

    @Test fun noMicrophoneHidesTheButtonNeverAsksAndOffersChat() =
        runTest(UnconfinedTestDispatcher()) {
            micGranted = false // RECORD_AUDIO not granted either: still never requested on a device with no mic (K26)
            val (voice, s) = session(hasMicrophone = false)
            assertTrue("the screen hides the hold button", s.noMicrophone)
            assertEquals("explained before any press", MicUnavailableReason.NO_MICROPHONE.userMessage, s.notice.value)
            assertTrue("typing in chat is offered", s.openChatSuggested.value)

            s.press()
            s.release()
            s.press()
            assertNothingStarted()
            assertEquals(0, permissionRequests)
            assertEquals(PushToTalkState.IDLE, s.state.value)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(MicUnavailableReason.NO_MICROPHONE.userMessage, s.notice.value)
            assertTrue(s.openChatSuggested.value)
        }

    @Test fun withAMicrophoneTheHoldButtonShowsAndNoNoticeStarts() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            assertFalse(s.noMicrophone)
            assertNull(s.notice.value)
            assertFalse(s.openChatSuggested.value)
        }

    @Test fun onlineRecognitionOptInListens() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session(allowOnline = true, speechInput = RecognizerAvailability(onDevice = false, online = true))
            s.press()
            assertEquals(PushToTalkState.LISTENING, s.state.value)
            assertEquals(1, recognizer.listens)
        }

    @Test fun closeStopsListening() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.press()
            s.close()
            assertFalse(recognizer.open)
            assertTrue(sent.isEmpty())
        }

    @Test fun ungatedUserGoesToOnboardingAndTheMicNeverOpens() =
        runTest(UnconfinedTestDispatcher()) {
            gatePassed = false // age screen or AI notice not done yet (or onboarding)
            val (voice, s) = session()
            s.press()
            s.release()
            assertEquals(1, gateRequests)
            assertNothingStarted()
            assertEquals(0, permissionRequests)
            assertEquals(PushToTalkState.IDLE, s.state.value)
            assertTrue(voice.micState.value != MicState.LISTENING)
            assertTrue(speaker.spoken.isEmpty())
        }

    @Test fun transcriptIsNotSubmittedIfTheGateIsNoLongerPassed() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, s) = session()
            s.press()
            gatePassed = false // e.g. data reset while the screen was open
            s.release()
            assertTrue(sent.isEmpty())
            assertEquals(1, gateRequests)
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun crisisCardIsShownAsACardAndNeverSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            crisisTurn = true
            val (_, s) = session()
            s.press()
            s.release()
            assertEquals(listOf(SystemCard.CRISIS), s.cards.value.map { it.system })
            assertEquals(
                ComplianceCopy.CRISIS_LINE,
                s.cards.value
                    .single()
                    .text,
            )
            assertNull(s.reply.value) // not Maya's reply
            assertEquals(PushToTalkState.IDLE, s.state.value)
            assertTrue("nothing spoken, not even in Maya's voice", speaker.spoken.isEmpty())
        }

    @Test fun aiNoticeIsACardWhileMayasReplyIsStillShownAndSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            cardBeforeReply = SystemCard.AI_NOTICE
            val (_, s) = session()
            s.press()
            s.release()
            assertEquals(listOf(SystemCard.AI_NOTICE), s.cards.value.map { it.system })
            assertEquals("Timer set for ten minutes.", s.reply.value)
            assertEquals(listOf("Timer set for ten minutes."), speaker.spoken) // the banner text is never spoken
        }

    private fun systemCard(
        id: Long,
        card: SystemCard,
    ) = UiMessage(
        id,
        fromUser = false,
        text = if (card == SystemCard.CRISIS) ComplianceCopy.CRISIS_LINE else ComplianceCopy.AI_NOTICE_BANNER,
        system = card,
    )

    // No working speech engine: the reply is shown, never sent to the engine, and the screen says why.
    @Test fun noVoiceShowsTheReplyAndTheNoticeWithoutSpeaking() =
        runTest(UnconfinedTestDispatcher()) {
            var next: TtsInitResult = TtsInitResult.Unavailable(SpeechOutputUnavailable.INIT_FAILED)
            val output = SystemSpeechOutput(TtsInitResult.Unavailable(SpeechOutputUnavailable.INIT_FAILED), RecoverableTtsEngine()) { next }
            val (voice, s) = session(speechOutput = output)
            s.press()
            s.release()
            assertEquals("Timer set for ten minutes.", s.reply.value)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(PushToTalkState.IDLE, s.state.value)
            assertEquals(SpeechOutputUnavailable.INIT_FAILED, s.speechNotice.value)

            s.press() // a new turn clears it until the next reply
            assertNull(s.speechNotice.value)
            s.release()
            assertEquals(SpeechOutputUnavailable.INIT_FAILED, s.speechNotice.value)

            next = TtsInitResult.Ready(WorkingTtsEngine)
            voice.refreshSpeechOutput()?.join() // the activity resumed
            assertNull(s.speechNotice.value)
        }

    @Test fun theScreenStaysUpWhileTheNoticeShowsAndRechecksOnResume() {
        val activity = java.io.File("src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkActivity.kt").readText()
        assertTrue(activity.contains("!crisis && !noVoice"))
        assertTrue(activity.contains("voice?.refreshSpeechOutput()"))
        assertTrue(activity.contains("SpeechUnavailableNotice(it)"))
    }
}
