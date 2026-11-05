package com.kokannadian.companion.voice.settings

import com.kokannadian.companion.core.companion.VoiceHints
import com.kokannadian.companion.voice.EventedSpeechSynthesizer
import com.kokannadian.companion.voice.FakePushToTalk
import com.kokannadian.companion.voice.FakeTtsEngine
import com.kokannadian.companion.voice.InMemoryPreferencesDataStore
import com.kokannadian.companion.voice.RecoverableTtsEngine
import com.kokannadian.companion.voice.SpeechOutputCopy
import com.kokannadian.companion.voice.SpeechOutputUnavailable
import com.kokannadian.companion.voice.SystemSpeechOutput
import com.kokannadian.companion.voice.TtsInitResult
import com.kokannadian.companion.voice.TtsVoice
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettingsRepository
import com.kokannadian.companion.voice.VoiceSetupTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Settings › Voice and the debug Play all row on a phone with no working speech engine. */
@OptIn(ExperimentalCoroutinesApi::class)
class NoSpeechEngineSettingsTest {
    private val engine = FakeTtsEngine().apply { voices = listOf(TtsVoice("en-us-x-a", "English (United States)", "en-US")) }
    private val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())
    private var next: TtsInitResult = TtsInitResult.Unavailable(SpeechOutputUnavailable.NO_ENGINE)

    private fun TestScope.holder(reason: SpeechOutputUnavailable = SpeechOutputUnavailable.NO_ENGINE): VoiceSettingsStateHolder {
        val system = RecoverableTtsEngine()
        val monitor = SystemSpeechOutput(TtsInitResult.Unavailable(reason), system) { next }
        val voice = VoiceController(EventedSpeechSynthesizer(system), FakePushToTalk(), backgroundScope, speechOutput = monitor)
        return VoiceSettingsStateHolder(
            repo,
            voice,
            backgroundScope,
            hasMicPermission = { false },
            voiceHints = flowOf(VoiceHints.FEMALE_BRIGHT),
            debugTools = true,
        )
    }

    @Test fun theSectionAndThePlayAllRowShowTheMessageAndNothingIsSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            val h = holder(SpeechOutputUnavailable.LANGUAGE_MISSING_DATA)
            val ui = h.uiState.value
            assertFalse(ui.canSpeak)
            assertEquals(SpeechOutputUnavailable.LANGUAGE_MISSING_DATA, ui.speechUnavailable)
            assertTrue("the debug row stays, to say why", ui.playAllAvailable)
            assertEquals(SpeechOutputCopy.MESSAGE, PlayAllCopy.status(ui))

            h.togglePreview()
            h.togglePlayAllCompanionVoices()
            assertTrue(engine.spoken.isEmpty())
            assertFalse(h.uiState.value.playingAll)
        }

    @Test fun setUpVoiceOpensOnlyAfterConfirm() =
        runTest(UnconfinedTestDispatcher()) {
            val h = holder(SpeechOutputUnavailable.NO_ENGINE)
            assertNull(h.confirmVoiceSetup()) // no dialog yet: nothing to open
            h.requestVoiceSetup()
            assertEquals(VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY, h.uiState.value.voiceSetup) // dialog, Play suggested
            h.dismissVoiceSetup()
            assertNull(h.uiState.value.voiceSetup)
            assertNull(h.confirmVoiceSetup())

            h.requestVoiceSetup()
            h.chooseVoiceSetup(VoiceSetupTarget.SPEECH_SETTINGS)
            assertEquals(VoiceSetupTarget.SPEECH_SETTINGS, h.confirmVoiceSetup())
            assertNull(h.uiState.value.voiceSetup)
        }

    @Test fun recoveryOnResumeClearsTheMessageAndListsVoices() =
        runTest(UnconfinedTestDispatcher()) {
            val h = holder()
            h.requestVoiceSetup()
            h.refreshSpeechOutput() // still broken
            assertEquals(SpeechOutputUnavailable.NO_ENGINE, h.uiState.value.speechUnavailable)

            next = TtsInitResult.Ready(engine) // engine installed, back in the app
            h.refreshSpeechOutput()
            val ui = h.uiState.value
            assertNull(ui.speechUnavailable)
            assertTrue(ui.canSpeak)
            assertNull("dialog closed", ui.voiceSetup)
            assertNull(PlayAllCopy.status(ui))
            assertEquals(listOf("en-us-x-a"), ui.voices.map { it.name })
            h.togglePreview()
            assertEquals(1, engine.spoken.size)
        }

    @Test fun theScreenRechecksOnResumeAndShowsTheNoticeInPlaceOfTheControls() {
        val section =
            File("src/main/kotlin/com/kokannadian/companion/voice/settings/VoiceSettingsSection.kt").readText()
        assertTrue(section.contains("OnResume(state::refreshSpeechOutput)"))
        assertTrue(section.contains("SpeechUnavailableNotice("))
        assertTrue(section.contains("enabled = ui.speechUnavailable == null"))
    }
}
