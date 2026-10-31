package com.kokannadian.companion.voice.settings

import com.kokannadian.companion.core.companion.VoiceHints
import com.kokannadian.companion.voice.BuildConfig
import com.kokannadian.companion.voice.CompanionAudition
import com.kokannadian.companion.voice.EventedSpeechSynthesizer
import com.kokannadian.companion.voice.FakePushToTalk
import com.kokannadian.companion.voice.FakeTtsEngine
import com.kokannadian.companion.voice.InMemoryPreferencesDataStore
import com.kokannadian.companion.voice.TtsEngineChoice
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettings
import com.kokannadian.companion.voice.VoiceSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The debug-only "Play all companion voices" row: gating, status line, stop, and that nothing is saved. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayAllCompanionVoicesTest {
    private val engine = FakeTtsEngine()
    private val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())

    private fun TestScope.holder(debugTools: Boolean? = null): VoiceSettingsStateHolder {
        val voice = VoiceController(EventedSpeechSynthesizer(engine), FakePushToTalk(), backgroundScope)
        val hints = flowOf(VoiceHints.FEMALE_BRIGHT)
        return if (debugTools == null) {
            VoiceSettingsStateHolder(repo, voice, backgroundScope, hasMicPermission = { false }, voiceHints = hints)
        } else {
            VoiceSettingsStateHolder(
                repo,
                voice,
                backgroundScope,
                hasMicPermission = { false },
                voiceHints = hints,
                debugTools = debugTools,
            )
        }
    }

    private fun finishLast() {
        engine.listener.onStart(engine.lastId())
        engine.listener.onDone(engine.lastId())
    }

    @Test fun releaseBuildsHaveNoRowAndTheActionDoesNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val h = holder(debugTools = false)
            assertFalse(h.uiState.value.playAllAvailable)
            h.togglePlayAllCompanionVoices()
            assertTrue(engine.spoken.isEmpty())
            assertFalse(h.uiState.value.playingAll)
            assertNull(PlayAllCopy.status(h.uiState.value))
        }

    @Test fun debugBuildsShowTheRow() =
        runTest(UnconfinedTestDispatcher()) {
            assertTrue(holder(debugTools = true).uiState.value.playAllAvailable)
        }

    /** Runs in both unit-test variants: testDebugUnitTest (row shown) and testReleaseUnitTest (row absent). */
    @Test fun theDefaultFollowsThisBuildsDebugFlag() =
        runTest(UnconfinedTestDispatcher()) {
            assertEquals(BuildConfig.DEBUG, DEFAULT_DEBUG_TOOLS)
            assertEquals(BuildConfig.DEBUG, holder().uiState.value.playAllAvailable)
        }

    @Test fun showsWhoIsPlayingAndStopsWithoutSavingAnything() =
        runTest(UnconfinedTestDispatcher()) {
            repo.pickPiperVoice("en_GB-cori-high")
            repo.setEngine(TtsEngineChoice.PIPER)
            val saved = repo.settings.first()
            val h = holder(debugTools = true)

            h.togglePlayAllCompanionVoices()
            assertTrue(h.uiState.value.playingAll)
            assertEquals("Now playing: Maya (system voice)", PlayAllCopy.status(h.uiState.value)) // no Piper wired here
            finishLast()
            assertEquals("Now playing: Juno (system voice)", PlayAllCopy.status(h.uiState.value))
            assertEquals(2, engine.spoken.size)

            h.togglePlayAllCompanionVoices() // Stop
            assertFalse(h.uiState.value.playingAll)
            assertNull(h.uiState.value.nowPlaying)
            assertEquals(2, engine.spoken.size) // Kai never started
            assertEquals(saved, repo.settings.first())
            assertFalse(h.uiState.value.followsCompanion)
            assertEquals("en_GB-cori-high", h.uiState.value.settings.piperVoiceId)
        }

    @Test fun playsAllFourThenEnds() =
        runTest(UnconfinedTestDispatcher()) {
            val h = holder(debugTools = true)
            h.togglePlayAllCompanionVoices()
            repeat(4) { finishLast() }
            assertEquals(List(4) { VoiceController.PREVIEW_LINE }, engine.spoken.map { it.first })
            assertFalse(h.uiState.value.playingAll)
            assertEquals(VoiceSettings(), repo.settings.first())
        }

    @Test fun previewAndPlayAllStopEachOther() =
        runTest(UnconfinedTestDispatcher()) {
            val h = holder(debugTools = true)
            h.togglePlayAllCompanionVoices()
            h.togglePreview()
            assertFalse(h.uiState.value.playingAll)
            assertTrue(h.uiState.value.previewing)
            h.togglePlayAllCompanionVoices()
            assertFalse(h.uiState.value.previewing)
            assertTrue(h.uiState.value.playingAll)
        }

    @Test fun statusLine() {
        val kai = CompanionAudition("young_man", "Kai", "en_US-john-medium", VoiceSettings())
        assertNull(PlayAllCopy.status(VoiceSettingsUiState()))
        assertEquals(PlayAllCopy.STARTING, PlayAllCopy.status(VoiceSettingsUiState(playingAll = true)))
        assertEquals("Now playing: Kai (John)", PlayAllCopy.status(VoiceSettingsUiState(playingAll = true, nowPlaying = kai)))
    }
}
