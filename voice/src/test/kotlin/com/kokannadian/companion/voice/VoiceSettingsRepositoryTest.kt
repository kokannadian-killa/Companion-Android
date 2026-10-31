package com.kokannadian.companion.voice

import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSettingsRepositoryTest {
    private val store = InMemoryPreferencesDataStore()
    private val repo = VoiceSettingsRepository(store)

    @Test fun emptyStoreGivesDefaults() =
        runTest {
            assertEquals(VoiceSettings(), repo.settings.first())
        }

    @Test fun writesRoundTrip() =
        runTest {
            repo.setSpeakReplies(false)
            repo.setVoice("en-us-x-tpf-local")
            repo.setSpeechRate(1.25f)
            repo.setPitch(0.9f)
            repo.markMicPermissionRequested()
            assertEquals(
                VoiceSettings(
                    speakReplies = false,
                    voiceName = "en-us-x-tpf-local",
                    speechRate = 1.25f,
                    pitch = 0.9f,
                    micPermissionRequested = true,
                ),
                repo.settings.first(),
            )
        }

    @Test fun nullVoiceMeansDefault() =
        runTest {
            repo.setVoice("x")
            repo.setVoice(null)
            assertNull(repo.settings.first().voiceName)
        }

    @Test fun ratesAndPitchAreClampedOnWrite() =
        runTest {
            repo.setSpeechRate(9f)
            repo.setPitch(0.01f)
            val s = repo.settings.first()
            assertEquals(VoiceSettings.MAX_RATE, s.speechRate)
            assertEquals(VoiceSettings.MIN_PITCH, s.pitch)
        }

    @Test fun badStoredValuesAreClampedOnRead() =
        runTest {
            val bad =
                InMemoryPreferencesDataStore(
                    preferencesOf(
                        floatPreferencesKey("speech_rate") to Float.NaN,
                        floatPreferencesKey("pitch") to 50f,
                        stringPreferencesKey("voice_name") to "  ",
                    ),
                )
            val s = VoiceSettingsRepository(bad).settings.first()
            assertEquals(1.0f, s.speechRate)
            assertEquals(VoiceSettings.MAX_PITCH, s.pitch)
            assertNull(s.voiceName)
        }

    @Test fun resetKeepsMicRequestedFlag() =
        runTest {
            repo.setSpeakReplies(false)
            repo.setPitch(1.5f)
            repo.markMicPermissionRequested()
            repo.resetVoice()
            val s = repo.settings.first()
            assertTrue(s.speakReplies)
            assertEquals(1.0f, s.pitch)
            assertTrue(s.micPermissionRequested)
        }

    @Test fun defaultsAreNotPersistedUntilChanged() =
        runTest {
            repo.settings.first()
            assertEquals(0, store.writes)
            assertFalse(repo.settings.first().micPermissionRequested)
        }

    @Test fun matchMyCompanionIsOnByDefaultAndPickingAVoiceTurnsItOff() =
        runTest {
            assertTrue(repo.settings.first().piperFollowsCompanion)
            repo.setPiperVoice("en_US-kristin-medium") // auto-selected after a download: not the user's pick
            assertTrue(repo.settings.first().piperFollowsCompanion)
            repo.pickPiperVoice("en_GB-cori-high")
            assertEquals("en_GB-cori-high", repo.settings.first().piperVoiceId)
            assertFalse(repo.settings.first().piperFollowsCompanion)
            repo.setPiperVoice(null) // the picked voice was removed: still the user's setting, still off
            assertFalse(repo.settings.first().piperFollowsCompanion)
            repo.setPiperFollowsCompanion(true)
            assertTrue(repo.settings.first().piperFollowsCompanion)
            repo.resetVoice()
            assertEquals(VoiceSettings(), repo.settings.first())
        }

    @Test fun aVoiceSavedBeforeRosterVoicesStaysTheUsersPick() =
        runTest {
            val old = VoiceSettingsRepository(InMemoryPreferencesDataStore(preferencesOf(stringPreferencesKey("piper_voice_id") to "x")))
            assertFalse(old.settings.first().piperFollowsCompanion)
            old.setPiperVoice("y")
            assertFalse(old.settings.first().piperFollowsCompanion)
        }
}
