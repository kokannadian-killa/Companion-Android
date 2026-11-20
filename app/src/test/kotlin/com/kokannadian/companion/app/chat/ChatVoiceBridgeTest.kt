package com.kokannadian.companion.app.chat

import com.kokannadian.companion.app.testsupport.WorkingTtsEngine
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.NoopSpeechRecognizer
import com.kokannadian.companion.voice.NoopSpeechSynthesizer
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatVoiceBridgeTest {
    /** Speaks until stopped, so tests can observe TALKING and barge-in. */
    private class FakeSpeaker : SpeechSynthesizer {
        val spoken = mutableListOf<String>()
        var stops = 0
        private var current: CompletableDeferred<Unit>? = null

        override suspend fun speak(text: String) {
            spoken += text
            val done = CompletableDeferred<Unit>().also { current = it }
            done.await()
        }

        fun finish() = current?.complete(Unit)

        override fun stop() {
            stops++
            current?.complete(Unit)
        }
    }

    private class FakeMic : SpeechRecognizer {
        var next = CompletableDeferred<String?>()

        override suspend fun listenOnce(): String? = next.await()

        override fun cancel() {
            next.complete(null)
        }
    }

    private val speaker = FakeSpeaker()
    private val mic = FakeMic()
    private val chat = MutableStateFlow(ChatUiState(messages = listOf(UiMessage(1, false, "Earlier reply"))))
    private val sent = mutableListOf<String>()

    private fun TestScope.bridge(
        speakReplies: Boolean = true,
        speechInput: RecognizerAvailability = RecognizerAvailability.ON_DEVICE_ONLY,
        speechOutput: SpeechOutputMonitor? = null,
    ): Pair<VoiceController, ChatVoiceBridge> {
        val voice = VoiceController(speaker, mic, backgroundScope, speechInput = { speechInput }, speechOutput = speechOutput)
        voice.applySettings(VoiceSettings(speakReplies = speakReplies))
        return voice to ChatVoiceBridge(voice, chat, { sent += it }, backgroundScope)
    }

    private fun reply(
        id: Long,
        text: String,
        streaming: Boolean = false,
    ) = chat.update { s -> s.copy(messages = s.messages.filterNot { it.id == id } + UiMessage(id, false, text, streaming)) }

    @Test fun transcriptIsSentToChat() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = bridge()
            voice.toggleMic()
            assertEquals(MicState.LISTENING, voice.micState.value)
            mic.next.complete("  remind me at five  ")
            assertEquals(listOf("remind me at five"), sent)
            assertEquals(MicState.IDLE, voice.micState.value)
        }

    // collectEach: a send that throws (e.g. the gate failing) skips that transcript; the next one still goes to chat.
    @Test fun aThrowingSendSkipsOnlyThatTranscript() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController(speaker, mic, backgroundScope, speechInput = { RecognizerAvailability.ON_DEVICE_ONLY })
            var failNext = true
            ChatVoiceBridge(
                voice,
                chat,
                { text ->
                    if (failNext) {
                        failNext = false
                        throw IllegalStateException("send failed")
                    }
                    sent += text
                },
                backgroundScope,
            )
            voice.toggleMic()
            mic.next.complete("first")
            assertFalse(failNext)
            assertEquals(MicState.IDLE, voice.micState.value)
            mic.next = CompletableDeferred()
            voice.toggleMic()
            mic.next.complete("second")
            assertEquals(listOf("second"), sent)
        }

    @Test fun speaksNewFinishedRepliesOnlyOnce() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            reply(2, "Hel", streaming = true)
            assertTrue(speaker.spoken.isEmpty()) // still streaming
            reply(2, "Hello there!")
            chat.update { it.copy(avatar = AvatarState.HAPPY) } // unrelated update: no repeat
            assertEquals(listOf("Hello there!"), speaker.spoken) // "Earlier reply" was never read
        }

    // The approval ask is only on the card now (no bubble), so the bridge speaks the card's prompt itself, once.
    @Test fun speaksANewCardPromptOnceWhenThereIsNoBubble() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            val card = PendingAction.Confirm("set_alarm", "{}", "Want me to set an alarm for 6:00 AM? Tap Allow.", CallOrigin.MODEL)
            chat.update { it.copy(busy = true, pending = card) }
            assertTrue(speaker.spoken.isEmpty()) // not while the turn is still running
            chat.update { it.copy(busy = false) }
            chat.update { it.copy(avatar = AvatarState.ASKING) } // unrelated update: no repeat
            assertEquals(listOf(card.prompt), speaker.spoken)
        }

    @Test fun spokenYesWhileTheCardIsShownGoesToChat() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = bridge()
            val card = PendingAction.Confirm("set_alarm", "{}", "Want me to set an alarm? Tap Allow.", CallOrigin.MODEL)
            chat.update { it.copy(pending = card) }
            speaker.finish()
            voice.toggleMic()
            mic.next.complete("yes")
            assertEquals(listOf("yes"), sent) // ChatController.send treats it as Allow while the card is pending
        }

    @Test fun aReplyBubbleIsSpokenInsteadOfTheCardPrompt() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            val card = PendingAction.Confirm("set_alarm", "{}", "Want me to set an alarm? Tap Allow.", CallOrigin.MODEL)
            chat.update { s -> s.copy(pending = card, messages = s.messages + UiMessage(2, false, "Something different")) }
            assertEquals(listOf("Something different"), speaker.spoken)
        }

    @Test fun speakRepliesOffStaysSilent() =
        runTest(UnconfinedTestDispatcher()) {
            bridge(speakReplies = false)
            reply(2, "Hello there!")
            assertTrue(speaker.spoken.isEmpty())
        }

    @Test fun userMessagesAreNotSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            chat.update { it.copy(messages = it.messages + UiMessage(2, true, "hi")) }
            assertTrue(speaker.spoken.isEmpty())
        }

    @Test fun openingTheMicStopsSpeech() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = bridge()
            reply(2, "A long answer")
            val stopsBefore = speaker.stops
            voice.toggleMic()
            assertTrue(speaker.stops > stopsBefore)
            assertEquals(MicState.LISTENING, voice.micState.value)
        }

    @Test fun avatarFollowsListeningThenChat() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, b) = bridge()
            chat.update { it.copy(avatar = AvatarState.CELEBRATE) }
            assertEquals(AvatarState.CELEBRATE, b.avatar.value)
            voice.toggleMic()
            assertEquals(AvatarState.LISTENING, b.avatar.value)
            mic.next.complete(null)
            assertEquals(AvatarState.CELEBRATE, b.avatar.value)
        }

    @Test fun unavailableMicShowsTypingWorksLine() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, b) = bridge(speechInput = RecognizerAvailability.NONE)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            voice.toggleMic()
            val line = b.notice.value!!
            assertTrue(line, line.contains("Typing works", ignoreCase = true))
            b.dismissNotice()
            assertNull(b.notice.value)
            assertTrue(sent.isEmpty())
        }

    @Test fun refusedMicPermissionShowsALineInsteadOfNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, b) = bridge()
            voice.onMicPermissionResult(granted = false, canAskAgain = false) // "Don't ask again": no system prompt
            assertEquals(VoiceController.MIC_PERMISSION_BLOCKED, b.notice.value)
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)
            voice.onMicPermissionResult(granted = false, canAskAgain = true)
            assertEquals(VoiceController.MIC_PERMISSION_DENIED, b.notice.value)
            assertTrue(sent.isEmpty())
        }

    @Test fun chatMicPassesWhetherAndroidCanStillAsk() {
        val screen = java.io.File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt").readText()
        assertTrue(screen.contains("shouldShowRequestPermissionRationale(VoiceFactory.MIC_PERMISSION)"))
        assertTrue(screen.contains("controller.onMicPermissionResult(granted, canAskAgain)"))
    }

    @Test fun turningSpeakRepliesOffStopsTheReplyBeingRead() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = bridge()
            reply(2, "A long reply. With a second sentence.")
            assertEquals(1, speaker.spoken.size)
            val before = speaker.stops
            voice.applySettings(VoiceSettings(speakReplies = false)) // Settings › Voice, chat still open behind it
            assertEquals(before + 1, speaker.stops)
        }

    @Test fun streamingTokensAreNeverSpokenAndTheFinishedReplyOnceCleaned() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            listOf("*smiles*", "*smiles* Oh", "*smiles* Oh, **hi**", "*smiles* Oh, **hi** there 😊")
                .forEach { reply(2, it, streaming = true) }
            assertTrue(speaker.spoken.isEmpty())
            reply(2, "*smiles* Oh, **hi** there 😊")
            reply(2, "*smiles* Oh, **hi** there 😊") // same finished bubble again: not repeated
            assertEquals(listOf("Oh, hi there"), speaker.spoken)
        }

    @Test fun aNewTypedMessageStopsTheReplyBeingRead() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            reply(2, "First sentence. Second sentence. Third sentence.")
            val stopsBefore = speaker.stops
            chat.update { it.copy(messages = it.messages + UiMessage(3, true, "wait, actually")) }
            assertTrue(speaker.stops > stopsBefore)
        }

    @Test fun aNewReplyReplacesTheOneBeingReadAndIsSpokenInFull() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            reply(2, "Old reply.")
            reply(3, "New reply.")
            assertEquals(listOf("Old reply.", "New reply."), speaker.spoken)
            assertEquals(0, speaker.stops) // cancelling the old reply's job never stops the new one
        }

    @Test fun systemCardsNotesAndHiddenRepliesAreNeverSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            bridge()
            chat.update {
                it.copy(
                    messages =
                        it.messages +
                            UiMessage(2, false, "If you are in danger, call 911.", system = SystemCard.CRISIS) +
                            UiMessage(3, false, "You're chatting with an AI.", system = SystemCard.AI_NOTICE) +
                            UiMessage(4, false, "You're now chatting with Juno", note = true) +
                            UiMessage(5, false, "Hidden reply", hidden = true),
                )
            }
            assertTrue(speaker.spoken.isEmpty())
        }

    @Test fun avatarMapping() {
        assertEquals(
            AvatarState.TALKING,
            ChatVoiceBridge.avatarFor(AvatarState.IDLE, com.kokannadian.companion.voice.AvatarVoiceState.TALKING),
        )
        assertEquals(AvatarState.WAVE, ChatVoiceBridge.avatarFor(AvatarState.WAVE, com.kokannadian.companion.voice.AvatarVoiceState.IDLE))
        assertEquals("Microphone unavailable. Typing works.", micButtonLabel(MicState.UNAVAILABLE))
        MicUnavailableReason.entries.forEach { assertTrue(it.userMessage.isNotBlank()) }
    }

    // No working speech engine: the reply stays a bubble, nothing goes to the engine, the notice says why.
    @Test fun noVoiceShowsTheNoticeSpeaksNothingAndClearsOnRecovery() =
        runTest(UnconfinedTestDispatcher()) {
            var next: TtsInitResult = TtsInitResult.Unavailable(SpeechOutputUnavailable.NO_ENGINE)
            val output = SystemSpeechOutput(TtsInitResult.Unavailable(SpeechOutputUnavailable.NO_ENGINE), RecoverableTtsEngine()) { next }
            val (voice, bridge) = bridge(speechOutput = output)
            assertNull(bridge.speechNotice.value) // nothing to say yet
            reply(2, "Hello there!")
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(SpeechOutputUnavailable.NO_ENGINE, bridge.speechNotice.value)
            assertEquals(
                "text replies keep working",
                "Hello there!",
                chat.value.messages
                    .last()
                    .text,
            )

            bridge.dismissSpeechNotice() // OK
            assertNull(bridge.speechNotice.value)
            reply(3, "Still here.")
            assertEquals(SpeechOutputUnavailable.NO_ENGINE, bridge.speechNotice.value)

            next = TtsInitResult.Ready(WorkingTtsEngine)
            voice.refreshSpeechOutput()?.join() // the chat screen resumed
            assertNull(bridge.speechNotice.value)
        }

    @Test fun chatScreenRechecksOnResumeAndShowsTheNotice() {
        val screen = java.io.File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt").readText()
        assertTrue(screen.contains("OnResume { voice.controller.refreshSpeechOutput() }"))
        assertTrue(screen.contains("SpeechUnavailableNotice(it, onDismiss = voice.bridge::dismissSpeechNotice)"))
    }

    @Test fun micButtonIsHiddenOnlyWithoutAMicrophone() =
        runTest(UnconfinedTestDispatcher()) {
            val noMic =
                VoiceController(
                    NoopSpeechSynthesizer(),
                    NoopSpeechRecognizer(),
                    backgroundScope,
                    hasMicrophone = false,
                )
            assertFalse(showsMicButton(noMic))
            assertEquals(MicState.UNAVAILABLE, noMic.micState.value)
            assertTrue(showsMicButton(VoiceController.noop(backgroundScope)))
        }
}
