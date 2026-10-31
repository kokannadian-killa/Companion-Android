package com.kokannadian.companion.voice

import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.VoiceHints
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

/** The debug "Play all companion voices" audition ([VoiceController.auditionCompanions]). */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanionAuditionTest {
    private val savedLocale = Locale.getDefault()

    @Before fun englishDevice() = Locale.setDefault(Locale.US) // hint voices are picked in the device language

    @After fun restoreLocale() = Locale.setDefault(savedLocale)

    private val hintVoices =
        listOf(
            TtsVoice("en-us-x-sfg-local", "English · sfg", "en-US"), // female marker
            TtsVoice("en-us-x-iol-local", "English · iol", "en-US"), // male marker
        )
    private val system = FakeTtsEngine().apply { voices = hintVoices }
    private val piper = RosterVoices.byHint.values.associateWith { FakeTtsEngine() }
    private val installed = MutableStateFlow(setOf(RosterVoices.FEMALE_BRIGHT_VOICE, RosterVoices.MALE_BRIGHT_VOICE))

    /** The user's own saved choice: system engine, a hand-picked Piper voice, "Match my companion" off. */
    private val userSettings =
        VoiceSettings(engine = TtsEngineChoice.SYSTEM, piperVoiceId = "en_GB-cori-high", piperFollowsCompanion = false)

    private fun TestScope.controller(): VoiceController {
        val router = RoutingTtsEngine(system) { id -> piper[id]?.takeIf { id in installed.value } }
        val voice = VoiceController(EventedSpeechSynthesizer(router), FakePushToTalk(), backgroundScope)
        voice.bindInstalledPiperVoices(installed)
        voice.applySettings(userSettings)
        voice.setVoiceHint(VoiceHints.FEMALE_BRIGHT) // Maya is the active companion in Settings
        return voice
    }

    private data class Heard(
        val engine: FakeTtsEngine,
        val label: String,
        val settings: VoiceSettings,
        val pitch: Float, // what the engine had been given when the line was spoken
        val rate: Float,
        val voiceName: String?,
    )

    /** Waits for the next utterance on any engine, records it, then finishes it. */
    private fun next(
        voice: VoiceController,
        counts: MutableMap<FakeTtsEngine, Int>,
    ): Heard {
        val engines = listOf(system) + piper.values
        val e = engines.single { it.spoken.size > (counts[it] ?: 0) }
        counts[e] = e.spoken.size
        assertEquals(VoiceController.PREVIEW_LINE, e.spoken.last().first)
        val now = voice.audition.value!!
        val heard = Heard(e, now.label, now.settings, e.appliedPitch, e.appliedRate, e.appliedVoice)
        val id = e.lastId()
        e.listener.onStart(id)
        e.listener.onDone(id)
        return heard
    }

    /** What the app itself sends the speaker for this hint with Piper + "Match my companion" on (the real code path). */
    private fun appWouldSend(
        hint: String,
        engine: TtsEngineChoice,
    ): VoiceSettings =
        RosterVoices.applyCompanionVoice(
            VoiceHintStyle.effectiveSettings(
                userSettings.copy(engine = engine, piperFollowsCompanion = true),
                VoiceHintStyle.forHint(hint),
                hintVoices,
            ),
            RosterVoices.piperVoiceFor(hint),
            installed.value,
        )

    @Test fun playsEveryCompanionInRosterOrderWithItsOwnVoiceOrTheSystemFallback() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val before = voice.effectiveSettings()
            val job = launch { voice.auditionCompanions() }
            val counts = mutableMapOf<FakeTtsEngine, Int>()

            val maya = next(voice, counts) // LJ installed
            assertEquals(piper.getValue(RosterVoices.FEMALE_BRIGHT_VOICE), maya.engine)
            assertEquals("Maya (LJ)", maya.label)
            assertEquals(appWouldSend(VoiceHints.FEMALE_BRIGHT, TtsEngineChoice.PIPER), maya.settings)

            val juno = next(voice, counts) // Kristin not installed: system voice, Juno's style
            assertEquals(system, juno.engine)
            assertEquals("Juno (system voice)", juno.label)
            assertEquals(appWouldSend(VoiceHints.FEMALE_WARM, TtsEngineChoice.SYSTEM), juno.settings)
            assertEquals(0.95f, juno.pitch, 0.001f)
            assertEquals(1.0f, juno.rate, 0.001f)
            assertEquals("en-us-x-sfg-local", juno.voiceName)

            val kai = next(voice, counts) // John installed
            assertEquals(piper.getValue(RosterVoices.MALE_BRIGHT_VOICE), kai.engine)
            assertEquals("Kai (John)", kai.label)
            assertEquals(1.0f, kai.rate, 0.001f)

            val rowan = next(voice, counts) // Norman not installed: system voice, deep and slower
            assertEquals(system, rowan.engine)
            assertEquals("Rowan (system voice)", rowan.label)
            assertEquals(appWouldSend(VoiceHints.MALE_DEEP, TtsEngineChoice.SYSTEM), rowan.settings)
            assertEquals(0.8f, rowan.pitch, 0.001f)
            assertEquals(0.9f, rowan.rate, 0.001f)
            assertEquals("en-us-x-iol-local", rowan.voiceName)

            assertTrue(job.isCompleted)
            assertEquals(listOf("Maya", "Juno", "Kai", "Rowan"), CompanionRoster.all.map { it.defaultName })
            assertNull(voice.audition.value)
            assertEquals(before, voice.effectiveSettings()) // back on the user's own settings and Maya's hint
            assertEquals(userSettings, voice.settings.value)
        }

    @Test fun rowansOwnPiperVoicePlaysAtHisSlowerRate() =
        runTest(UnconfinedTestDispatcher()) {
            installed.value = RosterVoices.byHint.values.toSet()
            val voice = controller()
            val job = launch { voice.auditionCompanions(CompanionRoster.all.filter { it.id == CompanionRoster.ADULT_MAN }) }
            val norman = piper.getValue(RosterVoices.MALE_DEEP_VOICE)
            assertEquals(listOf(VoiceController.PREVIEW_LINE), norman.spoken.map { it.first })
            assertEquals("Rowan (Norman)", voice.audition.value!!.label)
            assertEquals(0.9f, norman.appliedRate, 0.001f)
            assertEquals(
                TtsEngineChoice.PIPER,
                voice.audition.value!!
                    .settings.engine,
            )
            job.cancel()
        }

    @Test fun cancellingStopsAtOnceAndRestoresTheUsersSettings() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = controller()
            val before = voice.effectiveSettings()
            val job = launch { voice.auditionCompanions() }
            assertEquals("Maya (LJ)", voice.audition.value!!.label)
            val stopsBefore = piper.getValue(RosterVoices.FEMALE_BRIGHT_VOICE).stops
            job.cancel()
            assertTrue(piper.getValue(RosterVoices.FEMALE_BRIGHT_VOICE).stops > stopsBefore) // speech cut off
            assertNull(voice.audition.value)
            assertEquals(before, voice.effectiveSettings())
            assertTrue(system.spoken.isEmpty()) // Juno never started
            assertEquals(1, piper.values.sumOf { it.spoken.size })
        }

    @Test fun labelNamesThePiperVoiceOrTheSystemVoice() {
        assertEquals("Kai (John)", CompanionAudition("young_man", "Kai", RosterVoices.MALE_BRIGHT_VOICE, VoiceSettings()).label)
        assertEquals("Kai (system voice)", CompanionAudition("young_man", "Kai", null, VoiceSettings()).label)
    }
}
