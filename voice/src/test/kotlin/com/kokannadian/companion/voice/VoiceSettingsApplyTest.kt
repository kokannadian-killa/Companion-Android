package com.kokannadian.companion.voice

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceSettingsApplyTest {
    private val engine =
        FakeTtsEngine().apply {
            voices = listOf(TtsVoice("warm", "English · warm", "en-US"), TtsVoice("bright", "English · bright", "en-GB"))
            autoComplete = true
        }

    private fun TestScope.controller() = VoiceController(EventedSpeechSynthesizer(engine), FakePushToTalk(), backgroundScope)

    @Test fun applyPushesRatePitchAndVoiceToEngine() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.applySettings(VoiceSettings(voiceName = "bright", speechRate = 1.5f, pitch = 0.8f))
            assertEquals(1.5f, engine.appliedRate)
            assertEquals(0.8f, engine.appliedPitch)
            assertEquals("bright", engine.appliedVoice)
        }

    @Test fun uninstalledVoiceFallsBackToDefault() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.applySettings(VoiceSettings(voiceName = "gone"))
            assertNull(engine.appliedVoice)
        }

    @Test fun bindFollowsRepository() =
        runTest(UnconfinedTestDispatcher()) {
            val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())
            val voice = controller()
            voice.bindSettings(repo.settings)
            repo.setSpeechRate(0.75f)
            repo.setVoice("warm")
            assertEquals(0.75f, engine.appliedRate)
            assertEquals("warm", engine.appliedVoice)
            assertEquals(0.75f, voice.settings.value.speechRate)
        }

    @Test fun speakRepliesOffSilencesRepliesButNotPreview() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.applySettings(VoiceSettings(speakReplies = false))
            voice.sayReply("a reply")
            assertTrue(engine.spoken.isEmpty())
            voice.preview()
            assertEquals(VoiceController.PREVIEW_LINE, engine.spoken.single().first)
        }

    @Test fun speakRepliesOnSpeaksReplies() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            voice.sayReply("a reply")
            assertEquals("a reply", engine.spoken.single().first)
        }

    @Test fun controllerListsEngineVoices() =
        runTest(UnconfinedTestDispatcher()) {
            assertEquals(listOf("warm", "bright"), controller().availableVoices().map { it.name })
            assertTrue(VoiceController.noop(backgroundScope).availableVoices().isEmpty())
        }

    @Test fun noopSpeakerIgnoresSettings() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController.noop(backgroundScope)
            voice.applySettings(VoiceSettings(speechRate = 2f))
            voice.sayReply("nothing")
            assertEquals(2f, voice.settings.value.speechRate)
        }

    @Test fun rebindReplacesPreviousFlow() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val a = MutableStateFlow(VoiceSettings(pitch = 0.6f))
            val b = MutableStateFlow(VoiceSettings(pitch = 1.4f))
            voice.bindSettings(a)
            voice.bindSettings(b)
            a.value = VoiceSettings(pitch = 0.7f)
            assertEquals(1.4f, engine.appliedPitch)
        }
}
