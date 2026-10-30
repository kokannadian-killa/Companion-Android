package com.kokannadian.companion.voice.settings

import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.VoiceHints
import com.kokannadian.companion.voice.EventedSpeechSynthesizer
import com.kokannadian.companion.voice.FakePushToTalk
import com.kokannadian.companion.voice.FakeTtsEngine
import com.kokannadian.companion.voice.InMemoryPreferencesDataStore
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.RecognizerAvailability
import com.kokannadian.companion.voice.TtsVoice
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceHintStyle
import com.kokannadian.companion.voice.VoiceSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceSettingsStateHolderTest {
    private val engine = FakeTtsEngine().apply { voices = listOf(TtsVoice("warm", "English · warm", "en-US")) }
    private val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())
    private var granted = false
    private val savedLocale = Locale.getDefault()

    @Before fun englishDevice() = Locale.setDefault(Locale.US) // hint voices are picked in the device language

    @After fun restoreLocale() = Locale.setDefault(savedLocale)

    private fun TestScope.setup(voiceHints: Flow<String?>? = null): Pair<VoiceSettingsStateHolder, VoiceController> {
        val voice = VoiceController(EventedSpeechSynthesizer(engine), FakePushToTalk(), backgroundScope, hasMicPermission = { granted })
        return VoiceSettingsStateHolder(repo, voice, backgroundScope, hasMicPermission = { granted }, voiceHints = voiceHints) to voice
    }

    /** Pitch, rate and voice the engine had when the preview line was spoken. */
    private fun previewWith(holder: VoiceSettingsStateHolder): Triple<Float, Float, String?> {
        holder.togglePreview()
        assertEquals(VoiceController.PREVIEW_LINE, engine.spoken.last().first)
        val heard = Triple(engine.appliedPitch, engine.appliedRate, engine.appliedVoice)
        holder.togglePreview() // stop
        return heard
    }

    private val hintVoices =
        listOf(
            TtsVoice("en-us-x-sfg-local", "English · sfg", "en-US"), // female marker
            TtsVoice("en-us-x-iol-local", "English · iol", "en-US"), // male marker
            TtsVoice("warm", "English · warm", "en-US"),
        )

    @Test fun previewUsesTheActiveCompanionsHint() =
        runTest(UnconfinedTestDispatcher()) {
            engine.voices = hintVoices
            val (holder, voice) = setup(MutableStateFlow(VoiceHints.MALE_DEEP))
            val (pitch, rate, name) = previewWith(holder)
            assertEquals(0.8f, pitch, 1e-4f)
            assertEquals(0.9f, rate, 1e-4f)
            assertEquals("en-us-x-iol-local", name)
            // The screen keeps showing the user's own values; only what the speaker gets changes.
            assertEquals(1.0f, holder.uiState.value.settings.pitch)
            assertEquals(VoiceHintStyle.forHint(VoiceHints.MALE_DEEP), voice.voiceHint.value)
        }

    @Test fun userPickedVoiceOverridesTheHintVoice() =
        runTest(UnconfinedTestDispatcher()) {
            engine.voices = hintVoices
            val (holder, _) = setup(MutableStateFlow(VoiceHints.MALE_DEEP))
            holder.selectVoice("warm")
            holder.setPitch(1.25f)
            val (pitch, _, name) = previewWith(holder)
            assertEquals("warm", name)
            assertEquals(1.25f * 0.8f, pitch, 1e-4f) // the hint still multiplies the user's slider
        }

    @Test fun nullOrUnknownHintPreviewsWithThePlainSettings() =
        runTest(UnconfinedTestDispatcher()) {
            engine.voices = hintVoices
            val hint = MutableStateFlow<String?>(null)
            val (holder, voice) = setup(hint)
            holder.setPitch(1.1f)
            assertEquals(Triple(1.1f, 1.0f, null), previewWith(holder))
            assertEquals(VoiceHintStyle.DEFAULT, voice.voiceHint.value)
            hint.value = "robot"
            assertEquals(Triple(1.1f, 1.0f, null), previewWith(holder))
        }

    @Test fun noHintFlowKeepsThePlainSettings() =
        runTest(UnconfinedTestDispatcher()) {
            engine.voices = hintVoices
            val (holder, voice) = setup()
            assertEquals(Triple(1.0f, 1.0f, null), previewWith(holder))
            assertEquals(VoiceHintStyle.DEFAULT, voice.voiceHint.value)
        }

    @Test fun switchingCompanionsChangesThePreview() =
        runTest(UnconfinedTestDispatcher()) {
            engine.voices = hintVoices
            val active = MutableStateFlow(CompanionRoster.default)
            val (holder, _) = setup(active.map { it.voiceHint })
            val maya = previewWith(holder)
            assertEquals(1.12f, maya.first, 1e-4f)
            assertEquals("en-us-x-sfg-local", maya.third)

            active.value = CompanionRoster.all.first { it.voiceHint == VoiceHints.MALE_DEEP }
            val deep = previewWith(holder)
            assertEquals(0.8f, deep.first, 1e-4f)
            assertEquals(0.9f, deep.second, 1e-4f)
            assertEquals("en-us-x-iol-local", deep.third)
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
