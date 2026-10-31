package com.kokannadian.companion.voice

import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.VoiceHints
import com.kokannadian.companion.voice.piper.LicenseStatus
import com.kokannadian.companion.voice.piper.PiperVoiceCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RosterVoicesTest {
    private val piper = VoiceSettings(engine = TtsEngineChoice.PIPER)
    private val all = RosterVoices.byHint.values.toSet()

    @Test fun everyHintHasItsOwnOfferedCommercialVoice() {
        assertEquals(VoiceHints.ALL, RosterVoices.byHint.keys)
        val offered = PiperVoiceCatalog.offered().associateBy { it.id }
        RosterVoices.byHint.values.forEach { id ->
            assertNotNull(id, offered[id])
            val v = offered.getValue(id)
            assertEquals(LicenseStatus.COMMERCIAL_OK, v.licenseStatus)
            assertTrue(v.license, v.license.startsWith("Public domain"))
            assertTrue(v.files.all { it.isPinned })
        }
        assertEquals("one distinct voice per hint", 4, all.size)
    }

    @Test fun eachRosterCompanionGetsAVoiceMatchingItsGender() {
        val offered = PiperVoiceCatalog.offered().associateBy { it.id }
        val expected =
            mapOf(
                CompanionRoster.MAYA to "en_US-ljspeech-high",
                CompanionRoster.ADULT_WOMAN to "en_US-kristin-medium",
                CompanionRoster.YOUNG_MAN to "en_US-john-medium",
                CompanionRoster.ADULT_MAN to "en_US-norman-medium",
            )
        CompanionRoster.all.forEach { c ->
            val id = RosterVoices.piperVoiceFor(c.voiceHint)
            assertEquals(c.id, expected[c.id], id)
            val description = offered.getValue(id!!).description.lowercase()
            when (VoiceHintStyle.forHint(c.voiceHint).gender) {
                VoiceHintStyle.Gender.FEMALE -> assertTrue(description, "female" in description)
                VoiceHintStyle.Gender.MALE -> assertTrue(description, " male" in description && "female" !in description)
                null -> error("roster companion ${c.id} has no gender")
            }
        }
    }

    @Test fun unknownOrBlankHintHasNoCompanionVoice() {
        assertNull(RosterVoices.piperVoiceFor(null))
        assertNull(RosterVoices.piperVoiceFor(""))
        assertNull(RosterVoices.piperVoiceFor("robot"))
        assertEquals(RosterVoices.MALE_DEEP_VOICE, RosterVoices.piperVoiceFor("  Male_Deep "))
    }

    @Test fun systemEngineStaysTheDefaultEvenWhenTheCompanionVoiceIsInstalled() {
        val s = VoiceSettings()
        assertEquals(s, RosterVoices.applyCompanionVoice(s, RosterVoices.FEMALE_BRIGHT_VOICE, all))
    }

    @Test fun companionVoiceWhenInstalled() {
        val out = RosterVoices.applyCompanionVoice(piper, RosterVoices.MALE_DEEP_VOICE, all)
        assertEquals(RosterVoices.MALE_DEEP_VOICE, out.piperVoiceId)
    }

    @Test fun notInstalledFallsBackToTheSystemVoiceNotAnotherCharactersVoice() {
        val s = piper.copy(piperVoiceId = RosterVoices.FEMALE_WARM_VOICE) // auto-selected after an earlier download
        val out = RosterVoices.applyCompanionVoice(s, RosterVoices.MALE_DEEP_VOICE, setOf(RosterVoices.FEMALE_WARM_VOICE))
        assertNull(out.piperVoiceId)
        assertEquals(TtsEngineChoice.PIPER, out.engine)
    }

    @Test fun userPickedVoiceOverridesTheCompanionVoice() {
        val s = piper.copy(piperVoiceId = "en_GB-cori-high", piperFollowsCompanion = false)
        assertEquals(s, RosterVoices.applyCompanionVoice(s, RosterVoices.MALE_DEEP_VOICE, all))
    }

    @Test fun noCompanionVoiceKeepsTheUsersChoice() {
        val s = piper.copy(piperVoiceId = "en_US-kristin-medium")
        assertEquals(s, RosterVoices.applyCompanionVoice(s, null, all))
    }

    @Test fun controllerRoutesEachCompanionToItsOwnInstalledPiperVoice() =
        runTest(UnconfinedTestDispatcher()) {
            val system = FakeTtsEngine().apply { autoComplete = true }
            val engines = all.associateWith { FakeTtsEngine().apply { autoComplete = true } }
            val installed = MutableStateFlow(setOf(RosterVoices.MALE_DEEP_VOICE))
            val router = RoutingTtsEngine(system) { id -> engines[id]?.takeIf { id in installed.value } }
            val voice = VoiceController(EventedSpeechSynthesizer(router), FakePushToTalk(), backgroundScope)
            voice.bindInstalledPiperVoices(installed)
            voice.applySettings(piper)

            voice.setVoiceHint(VoiceHints.MALE_DEEP)
            voice.say("Rowan here")
            assertEquals(listOf("Rowan here"), engines.getValue(RosterVoices.MALE_DEEP_VOICE).spoken.map { it.first })

            voice.setVoiceHint(VoiceHints.MALE_BRIGHT) // John isn't downloaded: system voice, with the hint's style
            voice.say("Kai here")
            assertEquals(listOf("Kai here"), system.spoken.map { it.first })
            assertNull(voice.effectiveSettings().piperVoiceId)

            installed.value = installed.value + RosterVoices.MALE_BRIGHT_VOICE // download finishes
            assertEquals(RosterVoices.MALE_BRIGHT_VOICE, voice.effectiveSettings().piperVoiceId)
            voice.say("Kai again")
            assertEquals(listOf("Kai again"), engines.getValue(RosterVoices.MALE_BRIGHT_VOICE).spoken.map { it.first })
            assertEquals(RosterVoices.MALE_BRIGHT_VOICE, voice.companionPiperVoice.value)
        }

    @Test fun controllerKeepsTheUsersPickAcrossCompanions() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController(EventedSpeechSynthesizer(FakeTtsEngine()), FakePushToTalk(), backgroundScope)
            voice.bindInstalledPiperVoices(MutableStateFlow(all))
            voice.applySettings(piper.copy(piperVoiceId = "en_US-kristin-medium", piperFollowsCompanion = false))
            voice.setVoiceHint(VoiceHints.MALE_DEEP)
            assertEquals("en_US-kristin-medium", voice.effectiveSettings().piperVoiceId)
            assertFalse(voice.effectiveSettings().piperFollowsCompanion)
        }
}
