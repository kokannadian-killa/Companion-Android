package com.kokannadian.companion.voice

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class SpeechInputPrivacyTest {
    private val onlineOnly = RecognizerAvailability(onDevice = false, online = true)
    private val both = RecognizerAvailability(onDevice = true, online = true)
    private val stt = FakePushToTalk()
    private val synth = FakeSynth()
    private var available = onlineOnly

    private fun TestScope.controller() = VoiceController(synth, stt, backgroundScope, speechInput = { available })

    // --- policy ---

    @Test fun onlineIsOffByDefault() {
        assertFalse(VoiceSettings().allowOnlineRecognition)
        assertNull(chooseSpeechInputRoute(onlineOnly, allowOnline = VoiceSettings().allowOnlineRecognition))
    }

    @Test fun onDeviceAlwaysWinsEvenWhenOnlineIsAllowed() {
        assertEquals(SpeechInputRoute.ON_DEVICE, chooseSpeechInputRoute(both, allowOnline = false))
        assertEquals(SpeechInputRoute.ON_DEVICE, chooseSpeechInputRoute(both, allowOnline = true))
    }

    @Test fun onlineOnlyAfterOptIn() {
        assertNull(chooseSpeechInputRoute(onlineOnly, allowOnline = false))
        assertEquals(SpeechInputRoute.ONLINE, chooseSpeechInputRoute(onlineOnly, allowOnline = true))
        assertEquals(MicUnavailableReason.ONLINE_RECOGNITION_OFF, micUnavailableReason(onlineOnly, allowOnline = false))
        assertNull(micUnavailableReason(onlineOnly, allowOnline = true))
    }

    @Test fun noRecognizerAtAll() {
        assertNull(chooseSpeechInputRoute(RecognizerAvailability.NONE, allowOnline = true))
        assertEquals(MicUnavailableReason.NO_RECOGNIZER, micUnavailableReason(RecognizerAvailability.NONE, allowOnline = true))
    }

    // --- controller: gated off by default ---

    @Test fun defaultSettingsKeepTheMicUnavailableWithoutOnDeviceRecognizer() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val notices = mutableListOf<String>()
            backgroundScope.launch { voice.micNotices.toList(notices) }

            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(MicUnavailableReason.ONLINE_RECOGNITION_OFF, voice.micUnavailableReason.value)
            assertTrue(voice.micUnavailableMessage.value!!.contains("Typing works"))

            voice.toggleMic()
            voice.startPushToTalk()
            assertEquals(0, stt.listens)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(2, notices.size)
            assertTrue(notices.all { it.contains("Typing works") })

            voice.onMicPermissionResult(granted = true)
            assertEquals(0, stt.listens)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
        }

    // --- controller: enabled path ---

    @Test fun optingInMakesTheOnlineRecognizerUsable() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val heard = mutableListOf<String>()
            backgroundScope.launch { voice.transcripts.toList(heard) }

            voice.applySettings(VoiceSettings(allowOnlineRecognition = true))
            assertEquals(MicState.IDLE, voice.micState.value)
            assertNull(voice.micUnavailableReason.value)
            assertNull(voice.micUnavailableMessage.value)

            voice.toggleMic()
            assertEquals(1, stt.listens)
            stt.next.complete("hello")
            assertEquals(listOf("hello"), heard)
        }

    @Test fun boundSettingsFromTheRepositoryEnableAndDisable() =
        runTest(UnconfinedTestDispatcher()) {
            val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())
            val voice = controller()
            voice.bindSettings(repo.settings)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)

            repo.setAllowOnlineRecognition(true)
            assertEquals(MicState.IDLE, voice.micState.value)

            voice.toggleMic()
            assertEquals(MicState.LISTENING, voice.micState.value)
            repo.setAllowOnlineRecognition(false) // turned off mid-session: stop using the online recognizer
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(1, stt.cancels)
        }

    @Test fun onDeviceRecognizerWorksWithTheDefaultSettings() =
        runTest(UnconfinedTestDispatcher()) {
            available = both
            val voice = controller()
            assertEquals(MicState.IDLE, voice.micState.value)
            voice.toggleMic()
            assertEquals(1, stt.listens)
        }

    // --- controller: unavailable path ---

    @Test fun noRecognizerStaysUnavailableEvenWhenOptedIn() =
        runTest(UnconfinedTestDispatcher()) {
            available = RecognizerAvailability.NONE
            val voice = controller()
            voice.applySettings(VoiceSettings(allowOnlineRecognition = true))
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(MicUnavailableReason.NO_RECOGNIZER, voice.micUnavailableReason.value)
            voice.startPushToTalk()
            assertEquals(0, stt.listens)
        }

    @Test fun noopRecognizerReportsNoRecognizer() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController(synth, NoopSpeechRecognizer(), backgroundScope)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            assertEquals(MicUnavailableReason.NO_RECOGNIZER, voice.micUnavailableReason.value)
            val overlay: OverlayVoice = voice
            assertEquals(MicUnavailableReason.NO_RECOGNIZER, overlay.micUnavailableReason.value)
        }

    @Test fun recognizerAppearingLaterIsPickedUpOnRefresh() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)
            available = both // e.g. the user installed an on-device language pack
            voice.refreshSpeechInput()
            assertEquals(MicState.IDLE, voice.micState.value)
        }

    // --- persistence ---

    @Test fun repositoryPersistsTheOptInAndResetKeepsIt() =
        runTest {
            val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())
            assertFalse(repo.settings.first().allowOnlineRecognition)
            repo.setAllowOnlineRecognition(true)
            assertTrue(repo.settings.first().allowOnlineRecognition)
            repo.resetVoice()
            assertTrue(repo.settings.first().allowOnlineRecognition)
            repo.setAllowOnlineRecognition(false)
            assertFalse(repo.settings.first().allowOnlineRecognition)
        }
}
