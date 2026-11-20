package com.kokannadian.companion.voice

import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** A phone with no working speech engine: detection, nothing spoken, and recovery on re-check. */
@OptIn(ExperimentalCoroutinesApi::class)
class NoSpeechEngineTest {
    // --- Detection (SpeechOutputCheck.classify, fed by AndroidTtsEngine.open) ---

    private fun classify(
        engines: Int = 1,
        init: Boolean = true,
        language: TtsLanguageResult? = TtsLanguageResult.AVAILABLE,
    ) = SpeechOutputCheck.classify(TtsProbe(engines, init, language))

    @Test fun noEngineInstalled() {
        assertEquals(SpeechOutputUnavailable.NO_ENGINE, classify(engines = 0, init = false, language = null))
        assertEquals(SpeechOutputUnavailable.NO_ENGINE, classify(engines = 0, init = true, language = null))
        assertNull("a bind that works wins over an empty engine list", classify(engines = 0))
    }

    @Test fun initReportedErrorOrTimedOut() {
        assertEquals(SpeechOutputUnavailable.INIT_FAILED, classify(init = false, language = null))
        assertEquals(SpeechOutputUnavailable.INIT_FAILED, classify(engines = -1, init = false, language = null)) // list unreadable
    }

    @Test fun languageMissingDataOrNotSupported() {
        assertEquals(SpeechOutputUnavailable.LANGUAGE_MISSING_DATA, classify(language = TtsLanguageResult.MISSING_DATA))
        assertEquals(SpeechOutputUnavailable.LANGUAGE_NOT_SUPPORTED, classify(language = TtsLanguageResult.NOT_SUPPORTED))
    }

    @Test fun aWorkingEngineIsAvailable() {
        assertNull(classify())
        assertNull(classify(engines = -1)) // engine list unreadable, but it started and has the language
    }

    @Test fun languageCodesMatchAndroid() {
        assertEquals(TextToSpeech.LANG_AVAILABLE, TtsLanguageResult.LANG_AVAILABLE)
        assertEquals(TextToSpeech.LANG_MISSING_DATA, TtsLanguageResult.LANG_MISSING_DATA)
        assertEquals(TextToSpeech.LANG_NOT_SUPPORTED, TtsLanguageResult.LANG_NOT_SUPPORTED)
        assertEquals(TtsLanguageResult.AVAILABLE, TtsLanguageResult.of(TextToSpeech.LANG_AVAILABLE))
        assertEquals(TtsLanguageResult.AVAILABLE, TtsLanguageResult.of(TextToSpeech.LANG_COUNTRY_AVAILABLE))
        assertEquals(TtsLanguageResult.AVAILABLE, TtsLanguageResult.of(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))
        assertEquals(TtsLanguageResult.MISSING_DATA, TtsLanguageResult.of(TextToSpeech.LANG_MISSING_DATA))
        assertEquals(TtsLanguageResult.NOT_SUPPORTED, TtsLanguageResult.of(TextToSpeech.LANG_NOT_SUPPORTED))
    }

    /** Device language first, then US English: the better result counts (missing data beats not supported). */
    @Test fun theBetterOfTheTwoLanguageTriesCounts() {
        val (a, m, n) = Triple(TtsLanguageResult.AVAILABLE, TtsLanguageResult.MISSING_DATA, TtsLanguageResult.NOT_SUPPORTED)
        assertEquals(a, TtsLanguageResult.best(n, a))
        assertEquals(m, TtsLanguageResult.best(n, m))
        assertEquals(m, TtsLanguageResult.best(m, n))
        assertEquals(n, TtsLanguageResult.best(n, n))
        assertEquals(a, TtsLanguageResult.best(a, null))
    }

    // --- Nothing is spoken while unavailable ---

    /** The real monitor, with the engine bind replaced: [next] is what the next re-check finds. */
    private class Rebind {
        var next: TtsInitResult = TtsInitResult.Unavailable(SpeechOutputUnavailable.NO_ENGINE)
        var rechecks = 0
    }

    private val tts = FakeTtsEngine().apply { autoComplete = true }

    private fun TestScope.noVoice(reason: SpeechOutputUnavailable = SpeechOutputUnavailable.NO_ENGINE): Pair<VoiceController, Rebind> {
        val system = RecoverableTtsEngine()
        val rebind = Rebind()
        val monitor =
            SystemSpeechOutput(TtsInitResult.Unavailable(reason), system) {
                rebind.rechecks++
                rebind.next
            }
        val voice = VoiceController(EventedSpeechSynthesizer(system), FakePushToTalk(), backgroundScope, speechOutput = monitor)
        voice.applySettings(VoiceSettings(speechRate = 1.5f))
        return voice to rebind
    }

    @Test fun noSpeakIsAttemptedInAnySpeakPathAndEachOneNotifies() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = noVoice(SpeechOutputUnavailable.LANGUAGE_MISSING_DATA)
            val notices = mutableListOf<SpeechOutputUnavailable>()
            backgroundScope.launch { voice.speechNotices.toList(notices) }
            assertFalse(voice.canSpeak)
            assertEquals(SpeechOutputUnavailable.LANGUAGE_MISSING_DATA, voice.speechUnavailable.value)

            voice.sayReply("Here's your reply.") // chat and push-to-talk replies
            voice.preview() // Settings › Preview voice
            voice.auditionCompanions() // debug "Play all companion voices"
            assertTrue(tts.spoken.isEmpty())
            assertNull(voice.audition.value)
            assertEquals(List(3) { SpeechOutputUnavailable.LANGUAGE_MISSING_DATA }, notices)
        }

    @Test fun speakRepliesOffStaysSilentWithoutANotice() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, _) = noVoice()
            val notices = mutableListOf<SpeechOutputUnavailable>()
            backgroundScope.launch { voice.speechNotices.toList(notices) }
            voice.applySettings(VoiceSettings(speakReplies = false))
            voice.sayReply("Hi")
            assertTrue(notices.isEmpty())
        }

    @Test fun theNoOpSynthesizerCountsAsNoEngine() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController.noop(backgroundScope)
            assertEquals(SpeechOutputUnavailable.NO_ENGINE, voice.speechUnavailable.value)
            assertFalse(voice.canSpeak)
        }

    // --- Recovery ---

    @Test fun recheckWhileStillBrokenKeepsTheMessageWithTheNewReason() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, monitor) = noVoice(SpeechOutputUnavailable.NO_ENGINE)
            monitor.next = TtsInitResult.Unavailable(SpeechOutputUnavailable.LANGUAGE_NOT_SUPPORTED)
            voice.refreshSpeechOutput()?.join()
            assertEquals(SpeechOutputUnavailable.LANGUAGE_NOT_SUPPORTED, voice.speechUnavailable.value)
            assertTrue(tts.spoken.isEmpty())
        }

    @Test fun recoveryClearsTheMessageAppliesSettingsAndSpeaks() =
        runTest(UnconfinedTestDispatcher()) {
            val (voice, monitor) = noVoice()
            monitor.next = TtsInitResult.Ready(tts) // e.g. an engine was installed from Google Play
            voice.refreshSpeechOutput()?.join()
            assertNull(voice.speechUnavailable.value)
            assertTrue(voice.canSpeak)
            assertEquals(1.5f, tts.appliedRate, 0.001f) // the user's settings reach the new engine
            voice.sayReply("Back again.")
            assertEquals(listOf("Back again."), tts.spoken.map { it.first }) // the old synthesizer's listener was handed over
            assertFalse(voice.isSpeaking.value)

            voice.refreshSpeechOutput()
            assertEquals("no re-bind while voice works", 1, monitor.rechecks)
        }

    // --- SystemSpeechOutput / RecoverableTtsEngine ---

    @Test fun systemSpeechOutputOnlyRebindsWhileUnavailable() =
        runTest(UnconfinedTestDispatcher()) {
            var opens = 0
            val engine = RecoverableTtsEngine()
            val monitor =
                SystemSpeechOutput(TtsInitResult.Unavailable(SpeechOutputUnavailable.INIT_FAILED), engine) {
                    opens++
                    TtsInitResult.Ready(tts)
                }
            assertFalse(engine.attached)
            assertFalse(engine.speak("x", "1"))
            assertNull(monitor.recheck())
            assertTrue(engine.attached)
            assertNull(monitor.recheck())
            assertEquals(1, opens)

            val ready = SystemSpeechOutput(TtsInitResult.Ready(FakeTtsEngine()), RecoverableTtsEngine()) { error("not called") }
            assertNull(ready.unavailable.value)
            assertNull(ready.recheck())
        }

    @Test fun aRebindThatThrowsOnResumeKeepsVoiceOffInsteadOfCrashing() =
        runTest(UnconfinedTestDispatcher()) {
            var refuses = true
            val engine = RecoverableTtsEngine()
            val monitor =
                SystemSpeechOutput(TtsInitResult.Unavailable(SpeechOutputUnavailable.NO_ENGINE), engine) {
                    if (refuses) throw SecurityException("engine service refused the bind")
                    TtsInitResult.Ready(tts)
                }
            assertEquals(SpeechOutputUnavailable.NO_ENGINE, monitor.recheck())
            assertEquals(SpeechOutputUnavailable.NO_ENGINE, monitor.unavailable.value)
            assertFalse(engine.attached)
            refuses = false // the engine is fixed; the next resume picks it up
            assertNull(monitor.recheck())
            assertTrue(engine.attached)
        }

    @Test fun aRebindCancelledOnResumeIsNotSwallowed() =
        runTest(UnconfinedTestDispatcher()) {
            val monitor =
                SystemSpeechOutput(TtsInitResult.Unavailable(SpeechOutputUnavailable.INIT_FAILED), RecoverableTtsEngine()) {
                    throw CancellationException("screen closed")
                }
            try {
                monitor.recheck()
                fail("cancellation must propagate")
            } catch (_: CancellationException) {
                // expected
            }
        }
}
