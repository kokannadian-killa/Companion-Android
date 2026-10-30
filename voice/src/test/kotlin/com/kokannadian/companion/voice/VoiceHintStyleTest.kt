package com.kokannadian.companion.voice

import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.VoiceHints
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceHintStyleTest {
    private val googleVoices =
        listOf(
            TtsVoice("en-us-x-iol-local", "English (United States) · en-us-x-iol-local", "en-US"),
            TtsVoice("en-us-x-sfg-local", "English (United States) · en-us-x-sfg-local", "en-US"),
            TtsVoice("de-de-x-nfh-local", "German · de-de-x-nfh-local", "de-DE"),
            TtsVoice("fr-fr-x-frd-local#male_1-local", "French · fr-fr-x-frd-local#male_1-local", "fr-FR"),
        )

    @Test fun agreedTargets() {
        assertEquals(VoiceHintStyle(1.12f, 1.0f, VoiceHintStyle.Gender.FEMALE), VoiceHintStyle.forHint(VoiceHints.FEMALE_BRIGHT))
        assertEquals(VoiceHintStyle(0.95f, 1.0f, VoiceHintStyle.Gender.FEMALE), VoiceHintStyle.forHint(VoiceHints.FEMALE_WARM))
        assertEquals(VoiceHintStyle(1.0f, 1.0f, VoiceHintStyle.Gender.MALE), VoiceHintStyle.forHint(VoiceHints.MALE_BRIGHT))
        assertEquals(VoiceHintStyle(0.8f, 0.9f, VoiceHintStyle.Gender.MALE), VoiceHintStyle.forHint(VoiceHints.MALE_DEEP))
    }

    @Test fun mayaIsFemaleBright() {
        assertEquals(VoiceHintStyle.forHint(VoiceHints.FEMALE_BRIGHT), VoiceHintStyle.forHint(CompanionRoster.default.voiceHint))
    }

    @Test fun nullBlankOrUnknownIsTheDefault() {
        for (h in listOf(null, "", "  ", "robot_squeaky")) assertSame(VoiceHintStyle.DEFAULT, VoiceHintStyle.forHint(h))
        assertEquals(VoiceHintStyle.forHint(VoiceHints.MALE_DEEP), VoiceHintStyle.forHint(" Male_Deep "))
    }

    @Test fun defaultLeavesSettingsUntouched() {
        val s = VoiceSettings(speechRate = 1.3f, pitch = 0.7f)
        assertSame(s, VoiceHintStyle.effectiveSettings(s, VoiceHintStyle.DEFAULT, googleVoices, "en"))
    }

    @Test fun hintMultipliesTheUserSlidersAndClamps() {
        val deep = VoiceHintStyle.forHint(VoiceHints.MALE_DEEP)
        val e = VoiceHintStyle.effectiveSettings(VoiceSettings(speechRate = 1.5f, pitch = 1.0f), deep, emptyList(), "en")
        assertEquals(0.8f, e.pitch, 1e-4f)
        assertEquals(1.35f, e.speechRate, 1e-4f)
        val low = VoiceHintStyle.effectiveSettings(VoiceSettings(speechRate = 0.5f, pitch = 0.5f), deep, emptyList(), "en")
        assertEquals(VoiceSettings.MIN_PITCH, low.pitch)
        assertEquals(VoiceSettings.MIN_RATE, low.speechRate)
    }

    @Test fun bestEffortVoiceInTheDeviceLanguage() {
        assertEquals("en-us-x-sfg-local", VoiceHintStyle.pickVoice(VoiceHintStyle.Gender.FEMALE, googleVoices, "en"))
        assertEquals("en-us-x-iol-local", VoiceHintStyle.pickVoice(VoiceHintStyle.Gender.MALE, googleVoices, "en"))
        assertEquals("fr-fr-x-frd-local#male_1-local", VoiceHintStyle.pickVoice(VoiceHintStyle.Gender.MALE, googleVoices, "fr"))
        // No marked voice in the language: engine default (null), never a voice in another language.
        assertNull(VoiceHintStyle.pickVoice(VoiceHintStyle.Gender.FEMALE, googleVoices, "de"))
        assertNull(VoiceHintStyle.pickVoice(VoiceHintStyle.Gender.FEMALE, googleVoices, "fr"))
        assertNull(VoiceHintStyle.pickVoice(null, googleVoices, "en"))
        assertEquals(
            "en-US-SMTf00",
            VoiceHintStyle.pickVoice(VoiceHintStyle.Gender.FEMALE, listOf(TtsVoice("en-US-SMTf00", "x", "en-US")), "en"),
        )
    }

    @Test fun userPickedVoiceAlwaysWins() {
        val e =
            VoiceHintStyle.effectiveSettings(
                VoiceSettings(voiceName = "en-us-x-iol-local"),
                VoiceHintStyle.forHint(VoiceHints.FEMALE_BRIGHT),
                googleVoices,
                "en",
            )
        assertEquals("en-us-x-iol-local", e.voiceName)
        assertEquals(1.12f, e.pitch, 1e-4f)
    }

    // ---- wired through VoiceController ----

    private val engine = FakeTtsEngine().apply { autoComplete = true }

    private fun TestScope.controller() = VoiceController(EventedSpeechSynthesizer(engine), FakePushToTalk(), backgroundScope)

    @Test fun controllerAppliesTheHintOnTopOfUserSettingsAndKeepsUserValues() =
        runTest(UnconfinedTestDispatcher()) {
            val v = controller()
            v.applySettings(VoiceSettings(speechRate = 1.0f, pitch = 1.0f))
            assertEquals(1.0f, engine.appliedPitch)
            v.setVoiceHint(VoiceHints.MALE_DEEP)
            assertEquals(0.8f, engine.appliedPitch, 1e-4f)
            assertEquals(0.9f, engine.appliedRate, 1e-4f)
            assertEquals(1.0f, v.settings.value.pitch) // Settings still shows the user's own slider value
            v.applySettings(VoiceSettings(speechRate = 2.0f, pitch = 1.0f))
            assertEquals(1.8f, engine.appliedRate, 1e-4f)
            v.setVoiceHint(null)
            assertEquals(1.0f, engine.appliedPitch)
            assertEquals(2.0f, engine.appliedRate)
        }

    @Test fun controllerFollowsTheActiveCompanion() =
        runTest(UnconfinedTestDispatcher()) {
            val v = controller()
            val active = MutableStateFlow<String?>(VoiceHints.FEMALE_BRIGHT)
            v.bindVoiceHint(active)
            assertEquals(1.12f, engine.appliedPitch, 1e-4f)
            active.value = VoiceHints.FEMALE_WARM
            assertEquals(0.95f, engine.appliedPitch, 1e-4f)
            active.value = "unknown"
            assertSame(VoiceHintStyle.DEFAULT, v.voiceHint.value)
            assertEquals(1.0f, engine.appliedPitch)
        }

    @Test fun userVoiceOverridesHintVoiceInTheController() =
        runTest(UnconfinedTestDispatcher()) {
            engine.voices = listOf(TtsVoice("en-us-x-iol-local", "m", "en-US"), TtsVoice("en-us-x-sfg-local", "f", "en-US"))
            val v = controller()
            v.setVoiceHint(VoiceHints.MALE_BRIGHT)
            v.applySettings(VoiceSettings(voiceName = "en-us-x-sfg-local"))
            assertEquals("en-us-x-sfg-local", engine.appliedVoice)
        }
}
