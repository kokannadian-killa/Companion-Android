package com.kokannadian.companion.voice

import com.kokannadian.companion.core.avatar.AvatarState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceControllerTest {
    private val synth = FakeSynth()
    private val stt = FakePushToTalk()
    private var permitted = true

    private fun TestScope.controller() = VoiceController(synth, stt, backgroundScope, hasMicPermission = { permitted })

    @Test fun toggleListensAndEmitsTranscript() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val heard = mutableListOf<String>()
            backgroundScope.launch { voice.transcripts.toList(heard) }

            assertEquals(MicState.IDLE, voice.micState.value)
            voice.toggleMic()
            assertEquals(MicState.LISTENING, voice.micState.value)
            assertEquals(1, stt.listens)

            stt.next.complete(" remind me to call mom ")
            assertEquals(MicState.IDLE, voice.micState.value)
            assertEquals(listOf("remind me to call mom"), heard)
        }

    @Test fun secondTapIsPushToTalkRelease() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.toggleMic()
            voice.toggleMic()
            assertEquals(1, stt.stops)
            assertEquals(MicState.LISTENING, voice.micState.value) // waits for the final result
            stt.next.complete("done")
            assertEquals(MicState.IDLE, voice.micState.value)
        }

    @Test fun nothingHeardEmitsNoTranscript() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val heard = mutableListOf<String>()
            backgroundScope.launch { voice.transcripts.toList(heard) }
            voice.toggleMic()
            stt.next.complete(null)
            assertTrue(heard.isEmpty())
            assertEquals(MicState.IDLE, voice.micState.value)
        }

    @Test fun missingPermissionAsksInsteadOfListening() =
        runTest(UnconfinedTestDispatcher()) {
            permitted = false
            val voice = controller()
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)
            voice.toggleMic()
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)
            assertEquals(0, stt.listens)

            permitted = true
            voice.onMicPermissionResult(granted = true)
            assertEquals(MicState.LISTENING, voice.micState.value)
            assertEquals(1, stt.listens)
        }

    @Test fun deniedPermissionStaysNeedsPermission() =
        runTest(UnconfinedTestDispatcher()) {
            permitted = false
            val voice = controller()
            voice.onMicPermissionResult(granted = false)
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)
        }

    @Test fun deniedPermissionExplainsInsteadOfLookingDead() =
        runTest(UnconfinedTestDispatcher()) {
            permitted = false
            val voice = controller()
            val notices = mutableListOf<String>()
            backgroundScope.launch { voice.micNotices.toList(notices) }
            voice.onMicPermissionResult(granted = false) // Android can still ask
            voice.onMicPermissionResult(granted = false, canAskAgain = false) // "Don't ask again"
            assertEquals(listOf(VoiceController.MIC_PERMISSION_DENIED, VoiceController.MIC_PERMISSION_BLOCKED), notices)
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)
            assertEquals(0, stt.listens)
        }

    @Test fun grantedPermissionEmitsNoNotice() =
        runTest(UnconfinedTestDispatcher()) {
            permitted = false
            val voice = controller()
            val notices = mutableListOf<String>()
            backgroundScope.launch { voice.micNotices.toList(notices) }
            permitted = true
            voice.onMicPermissionResult(granted = true, canAskAgain = false)
            assertTrue(notices.isEmpty())
            assertEquals(MicState.LISTENING, voice.micState.value)
        }

    @Test fun turningSpeakRepliesOffStopsTheReplyBeingRead() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.applySettings(VoiceSettings(speakReplies = true))
            voice.applySettings(VoiceSettings(speakReplies = true, speechRate = 1.5f)) // other changes don't interrupt
            assertEquals(0, synth.stops)
            voice.applySettings(VoiceSettings(speakReplies = false))
            assertEquals(1, synth.stops)
            voice.applySettings(VoiceSettings(speakReplies = false, speechRate = 1.2f)) // already muted: no extra stop
            voice.applySettings(VoiceSettings(speakReplies = true)) // turning it back on doesn't stop anything
            assertEquals(1, synth.stops)
        }

    @Test fun permissionRevokedMidSession() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.toggleMic()
            stt.next.completeExceptionally(RecognitionException(RecognitionFailure.NO_PERMISSION))
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)
        }

    @Test fun engineErrorReturnsToIdle() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.toggleMic()
            stt.next.completeExceptionally(RecognitionException(RecognitionFailure.ENGINE_ERROR))
            assertEquals(MicState.IDLE, voice.micState.value)
        }

    @Test fun openingTheMicInterruptsSpeech() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            synth.isSpeaking.value = true
            voice.toggleMic()
            assertEquals(1, synth.stops)
        }

    @Test fun noopRecognizerMeansUnavailableMic() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController(synth, NoopSpeechRecognizer(), backgroundScope)
            assertFalse(voice.canListen)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            voice.toggleMic()
            voice.onMicPermissionResult(true)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
        }

    @Test fun noopSynthesizerIsSilent() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController(NoopSpeechSynthesizer(), stt, backgroundScope)
            assertFalse(voice.canSpeak)
            voice.say("hello") // must not throw or hang
            assertFalse(voice.isSpeaking.value)
        }

    @Test fun fullNoopControllerIsSafe() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController.noop(backgroundScope)
            voice.toggleMic()
            voice.say("hi")
            voice.close()
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
        }

    @Test fun sayGoesToSynthesizer() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.say("Good morning, sunshine.")
            assertEquals(listOf("Good morning, sunshine."), synth.said)
        }

    @Test fun avatarFollowsMicAndSpeech() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            assertNull(voice.avatarOverride.value)
            synth.isSpeaking.value = true
            assertEquals(AvatarState.TALKING, voice.avatarOverride.value)
            synth.isSpeaking.value = false
            assertNull(voice.avatarOverride.value)
            stt.next = CompletableDeferred()
            voice.toggleMic()
            assertEquals(AvatarState.LISTENING, voice.avatarOverride.value)
        }

    @Test fun avatarMapping() {
        assertEquals(AvatarState.LISTENING, avatarStateFor(MicState.LISTENING, speaking = true))
        assertEquals(AvatarState.TALKING, avatarStateFor(MicState.IDLE, speaking = true))
        assertNull(avatarStateFor(MicState.UNAVAILABLE, speaking = false))
    }

    @Test fun ttsEventsDriveTalkingEndToEnd() =
        runTest(UnconfinedTestDispatcher()) {
            val engine = FakeTtsEngine()
            val voice = VoiceController(EventedSpeechSynthesizer(engine), stt, backgroundScope)
            val say = launch { voice.say("Hi!") }
            engine.listener.onStart(engine.lastId())
            assertEquals(AvatarState.TALKING, voice.avatarOverride.value)
            engine.listener.onDone(engine.lastId())
            say.join()
            assertNull(voice.avatarOverride.value)
        }

    @Test fun sayReplyReadsTheCleanedTextNotTheMarkdownOrEmoji() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.sayReply("*smiles* That's **great** news 🎉! Read [this](https://example.com).")
            assertEquals(listOf("That's great news! Read this."), synth.said)
        }

    @Test fun aReplyWithNothingToSayIsNotSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.sayReply("😊 *hugs*")
            assertTrue(synth.said.isEmpty())
        }

    @Test fun switchingCompanionsStopsSpeechButTheFirstIdAndRepeatsDoNot() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val ids = MutableStateFlow("maya")
            voice.bindCompanion(ids)
            assertEquals(0, synth.stops)
            ids.value = "maya"
            assertEquals(0, synth.stops)
            ids.value = "juno"
            assertEquals(1, synth.stops)
        }

    @Test fun noMicrophoneIsUnavailableNeverAsksForPermissionAndNeverListens() =
        runTest(UnconfinedTestDispatcher()) {
            permitted = false // even without RECORD_AUDIO it must not ask: there is nothing to record with (K26)
            val voice = VoiceController(synth, stt, backgroundScope, hasMicPermission = { permitted }, hasMicrophone = false)
            val notices = mutableListOf<String>()
            backgroundScope.launch { voice.micNotices.toList(notices) }
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(MicUnavailableReason.NO_MICROPHONE, voice.micUnavailableReason.value)
            assertEquals(MicUnavailableReason.NO_MICROPHONE.userMessage, voice.micUnavailableMessage.value)

            voice.toggleMic()
            voice.onMicPermissionResult(granted = true)
            voice.onMicPermissionResultWithoutListening(granted = true)
            voice.startPushToTalk()
            voice.refreshSpeechInput()
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(0, stt.listens)
            assertEquals(listOf(MicUnavailableReason.NO_MICROPHONE.userMessage, MicUnavailableReason.NO_MICROPHONE.userMessage), notices)
        }

    @Test fun noMicrophoneWinsOverAMissingRecognizerAndOnlineOptIn() =
        runTest(UnconfinedTestDispatcher()) {
            val voice =
                VoiceController(
                    synth,
                    NoopSpeechRecognizer(),
                    backgroundScope,
                    speechInput = { RecognizerAvailability(onDevice = true, online = true) },
                    hasMicrophone = false,
                )
            voice.applySettings(VoiceSettings(allowOnlineRecognition = true))
            assertFalse(voice.hasMicrophone)
            assertEquals(MicUnavailableReason.NO_MICROPHONE, voice.micUnavailableReason.value)
        }

    @Test fun noMicrophoneLineIsFriendlyAndPronounFree() {
        val line = MicUnavailableReason.NO_MICROPHONE.userMessage
        assertTrue(line.contains("Typing works"))
        val words = line.lowercase().split(Regex("[^a-z']+")).toSet()
        for (pronoun in listOf("i", "i'm", "i'll", "me", "my", "she", "her", "he", "him", "his", "you", "your", "they", "them")) {
            assertFalse("\"$pronoun\" in: $line", pronoun in words)
        }
    }
}
