package com.kokannadian.companion.voice

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OverlayVoiceTest {
    private val engine = FakeTtsEngine()
    private val stt = FakePushToTalk()
    private var permitted = true

    private fun TestScope.overlay(): VoiceController =
        VoiceController(EventedSpeechSynthesizer(engine), stt, backgroundScope, hasMicPermission = { permitted })

    @Test fun longPressListensThenReleaseDeliversTranscript() =
        runTest(UnconfinedTestDispatcher()) {
            val o: OverlayVoice = overlay()
            val states = mutableListOf<AvatarVoiceState>()
            val heard = mutableListOf<String>()
            backgroundScope.launch { o.avatarVoiceState.toList(states) }
            backgroundScope.launch { o.transcripts.toList(heard) }

            o.startPushToTalk()
            assertEquals(AvatarVoiceState.LISTENING, o.avatarVoiceState.value)
            o.stopPushToTalk()
            assertEquals(1, stt.stops)
            stt.next.complete("what's on today")

            assertEquals(AvatarVoiceState.IDLE, o.avatarVoiceState.value)
            assertEquals(listOf("what's on today"), heard)
            assertEquals(listOf(AvatarVoiceState.IDLE, AvatarVoiceState.LISTENING, AvatarVoiceState.IDLE), states)
        }

    @Test fun speakingShowsTalkingThenIdle() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = overlay()
            val say = launch { voice.say("Morning!") }
            engine.listener.onStart(engine.lastId())
            assertEquals(AvatarVoiceState.TALKING, voice.avatarVoiceState.value)
            engine.listener.onDone(engine.lastId())
            say.join()
            assertEquals(AvatarVoiceState.IDLE, voice.avatarVoiceState.value)
        }

    @Test fun pressWhileTalkingInterruptsAndListens() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = overlay()
            val say = launch { voice.say("A long reply") }
            engine.listener.onStart(engine.lastId())
            voice.startPushToTalk()
            say.join()
            assertEquals(1, engine.stops)
            assertEquals(AvatarVoiceState.LISTENING, voice.avatarVoiceState.value)
        }

    @Test fun repeatedStartIsIgnored() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = overlay()
            voice.startPushToTalk()
            voice.startPushToTalk()
            assertEquals(1, stt.listens)
        }

    @Test fun releaseWithoutPressDoesNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = overlay()
            voice.stopPushToTalk()
            voice.cancelPushToTalk()
            assertEquals(0, stt.stops)
            assertEquals(0, stt.cancels)
            assertEquals(AvatarVoiceState.IDLE, voice.avatarVoiceState.value)
        }

    @Test fun cancelDropsSessionWithoutTranscript() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = overlay()
            val heard = mutableListOf<String>()
            backgroundScope.launch { voice.transcripts.toList(heard) }
            voice.startPushToTalk()
            voice.cancelPushToTalk()
            assertEquals(1, stt.cancels)
            assertEquals(MicState.IDLE, voice.micState.value)
            assertEquals(AvatarVoiceState.IDLE, voice.avatarVoiceState.value)
            assertTrue(heard.isEmpty())
        }

    @Test fun noPermissionStaysIdleAndFlagsIt() =
        runTest(UnconfinedTestDispatcher()) {
            permitted = false
            val voice = overlay()
            voice.startPushToTalk()
            assertEquals(0, stt.listens)
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)
            assertEquals(AvatarVoiceState.IDLE, voice.avatarVoiceState.value)
        }

    @Test fun noRecognizerMeansNoListening() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController(EventedSpeechSynthesizer(engine), NoopSpeechRecognizer(), backgroundScope)
            voice.startPushToTalk()
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(AvatarVoiceState.IDLE, voice.avatarVoiceState.value)
        }

    @Test fun stateMapping() {
        assertEquals(AvatarVoiceState.LISTENING, voiceStateFor(MicState.LISTENING, speaking = true))
        assertEquals(AvatarVoiceState.TALKING, voiceStateFor(MicState.IDLE, speaking = true))
        assertEquals(AvatarVoiceState.IDLE, voiceStateFor(MicState.NEEDS_PERMISSION, speaking = false))
    }
}
