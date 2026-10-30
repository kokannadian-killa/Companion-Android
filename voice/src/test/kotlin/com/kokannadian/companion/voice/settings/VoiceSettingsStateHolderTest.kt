package com.kokannadian.companion.voice.settings

import com.kokannadian.companion.voice.EventedSpeechSynthesizer
import com.kokannadian.companion.voice.FakePushToTalk
import com.kokannadian.companion.voice.FakeTtsEngine
import com.kokannadian.companion.voice.InMemoryPreferencesDataStore
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.RecognizerAvailability
import com.kokannadian.companion.voice.TtsVoice
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceSettingsStateHolderTest {
    private val engine = FakeTtsEngine().apply { voices = listOf(TtsVoice("warm", "English · warm", "en-US")) }
    private val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())
    private var granted = false

    private fun TestScope.setup(): Pair<VoiceSettingsStateHolder, VoiceController> {
        val voice = VoiceController(EventedSpeechSynthesizer(engine), FakePushToTalk(), backgroundScope, hasMicPermission = { granted })
        return VoiceSettingsStateHolder(repo, voice, backgroundScope, hasMicPermission = { granted }) to voice
    }

    @Test fun uiReflectsVoicesAndCapabilities() =
        runTest(UnconfinedTestDispatcher()) {
            val (holder, _) = setup()
            val ui = holder.uiState.value
            assertTrue(ui.canSpeak)
            assertTrue(ui.canListen)
            assertEquals(listOf("warm"), ui.voices.map { it.name })
            assertNull(ui.selectedVoice)
        }

    @Test fun editsPersistAndReachTheSpeaker() =
        runTest(UnconfinedTestDispatcher()) {
            val (holder, _) = setup()
            holder.selectVoice("warm")
            holder.setSpeechRate(1.3f)
            holder.setPitch(1.1f)
            holder.setSpeakReplies(false)
            val ui = holder.uiState.value
            assertEquals("warm", ui.selectedVoice?.name)
            assertFalse(ui.settings.speakReplies)
            assertEquals("warm", engine.appliedVoice)
            assertEquals(1.3f, engine.appliedRate)
            assertEquals(1.1f, engine.appliedPitch)
        }

    @Test fun previewTogglesAndStops() =
        runTest(UnconfinedTestDispatcher()) {
            val (holder, _) = setup()
            holder.togglePreview()
            assertTrue(holder.uiState.value.previewing)
            assertEquals(VoiceController.PREVIEW_LINE, engine.spoken.single().first)
            holder.togglePreview()
            assertFalse(holder.uiState.value.previewing)
            assertTrue(engine.stops >= 1)
        }

    @Test fun micPermissionFlow() =
        runTest(UnconfinedTestDispatcher()) {
            val (holder, voice) = setup()
            assertEquals(MicPermissionStatus.CAN_REQUEST, holder.uiState.value.mic)
            holder.onMicPermissionRequested()
            holder.onMicPermissionResult(isGranted = false, shouldShowRationale = true)
            assertEquals(MicPermissionStatus.CAN_REQUEST, holder.uiState.value.mic)
            holder.onMicPermissionResult(isGranted = false, shouldShowRationale = false)
            assertEquals(MicPermissionStatus.PERMANENTLY_DENIED, holder.uiState.value.mic)
            assertEquals(MicState.NEEDS_PERMISSION, voice.micState.value)

            granted = true // user flipped it in App settings
            holder.refreshMicPermission(shouldShowRationale = false)
            assertEquals(MicPermissionStatus.GRANTED, holder.uiState.value.mic)
            assertEquals(MicState.IDLE, voice.micState.value)
        }

    @Test fun permissionStatusRules() {
        assertEquals(MicPermissionStatus.GRANTED, micPermissionStatus(true, requestedBefore = true, shouldShowRationale = false))
        assertEquals(MicPermissionStatus.CAN_REQUEST, micPermissionStatus(false, requestedBefore = false, shouldShowRationale = false))
        assertEquals(MicPermissionStatus.CAN_REQUEST, micPermissionStatus(false, requestedBefore = true, shouldShowRationale = true))
        assertEquals(
            MicPermissionStatus.PERMANENTLY_DENIED,
            micPermissionStatus(false, requestedBefore = true, shouldShowRationale = false),
        )
    }

    @Test fun onlineRecognitionToggleIsOffByDefaultAndUpdatesTheMic() =
        runTest(UnconfinedTestDispatcher()) {
            granted = true
            val voice =
                VoiceController(
                    EventedSpeechSynthesizer(engine),
                    FakePushToTalk(),
                    backgroundScope,
                    hasMicPermission = { granted },
                    speechInput = { RecognizerAvailability(onDevice = false, online = true) },
                )
            val holder = VoiceSettingsStateHolder(repo, voice, backgroundScope, hasMicPermission = { granted })
            assertFalse(holder.uiState.value.settings.allowOnlineRecognition)
            assertEquals(MicUnavailableReason.ONLINE_RECOGNITION_OFF, holder.uiState.value.micUnavailableReason)
            assertEquals(MicState.UNAVAILABLE, voice.micState.value)

            holder.setAllowOnlineRecognition(true)
            assertTrue(holder.uiState.value.settings.allowOnlineRecognition)
            assertNull(holder.uiState.value.micUnavailableReason)
            assertEquals(MicState.IDLE, voice.micState.value)
        }
}
