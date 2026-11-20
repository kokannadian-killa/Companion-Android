package com.kokannadian.companion.voice

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoutingTtsEngineTest {
    private val system = FakeTtsEngine()
    private val piper = FakeTtsEngine()
    private var installed = true
    private val router = RoutingTtsEngine(system) { id -> if (installed && id == "kristin") piper else null }
    private val synth = EventedSpeechSynthesizer(router)
    private val piperSettings = VoiceSettings(engine = TtsEngineChoice.PIPER, piperVoiceId = "kristin")

    @Test fun systemByDefault() =
        runTest(UnconfinedTestDispatcher()) {
            system.autoComplete = true
            synth.speak("Hi")
            assertEquals(listOf("Hi"), system.spoken.map { it.first })
            assertTrue(piper.spoken.isEmpty())
        }

    @Test fun piperWhenChosenAndInstalled() =
        runTest(UnconfinedTestDispatcher()) {
            synth.applySettings(piperSettings.copy(speechRate = 1.25f, pitch = 1.3f))
            piper.autoComplete = true
            synth.speak("Hi")
            assertEquals(listOf("Hi"), piper.spoken.map { it.first })
            assertTrue(system.spoken.isEmpty())
            assertEquals(1.25f, piper.appliedRate)
            assertEquals(1.0f, piper.appliedPitch) // pitch is system-only
            assertEquals(1.3f, system.appliedPitch)
        }

    @Test fun notInstalledFallsBackToSystem() =
        runTest(UnconfinedTestDispatcher()) {
            installed = false
            synth.applySettings(piperSettings)
            system.autoComplete = true
            synth.speak("Hi")
            assertEquals(1, system.spoken.size)
        }

    @Test fun piperRefusalFallsBackWithTheSameUtteranceId() =
        runTest(UnconfinedTestDispatcher()) {
            synth.applySettings(piperSettings)
            piper.accept = false
            system.autoComplete = true
            val events = mutableListOf<UtteranceEvent>()
            backgroundScope.launch { synth.utteranceEvents.toList(events) }
            synth.speak("Hi")
            assertEquals("u1", system.lastId())
            assertEquals(listOf(UtteranceEvent.Started("u1"), UtteranceEvent.Done("u1")), events)
            assertEquals("Piper voice couldn't speak; using the system voice.", router.lastFallback.value)
        }

    @Test fun piperErrorBeforeStartIsReSpokenBySystemAndAvatarSeesOneUtterance() =
        runTest(UnconfinedTestDispatcher()) {
            synth.applySettings(piperSettings)
            val events = mutableListOf<UtteranceEvent>()
            val speaking = mutableListOf<Boolean>()
            backgroundScope.launch { synth.utteranceEvents.toList(events) }
            backgroundScope.launch { synth.isSpeaking.toList(speaking) }
            val say = launch { synth.speak("Morning!") }
            piper.listener.onError(piper.lastId()) // e.g. the model failed to load
            assertEquals(listOf("Morning!" to "u1"), system.spoken)
            system.listener.onStart("u1")
            assertTrue(synth.isSpeaking.value)
            system.listener.onDone("u1")
            say.join()
            assertEquals(listOf(UtteranceEvent.Started("u1"), UtteranceEvent.Done("u1")), events)
            assertEquals(listOf(false, true, false), speaking)
        }

    @Test fun piperErrorAfterStartEndsTheUtteranceAsFailed() =
        runTest(UnconfinedTestDispatcher()) {
            synth.applySettings(piperSettings)
            val events = mutableListOf<UtteranceEvent>()
            backgroundScope.launch { synth.utteranceEvents.toList(events) }
            val say = launch { synth.speak("Hi") }
            piper.listener.onStart("u1")
            piper.listener.onError("u1")
            say.join()
            assertTrue(system.spoken.isEmpty())
            assertEquals(UtteranceEvent.Done("u1", failed = true), events.last())
            assertNull(router.lastFallback.value)
            assertFalse(synth.isSpeaking.value)
        }

    @Test fun stopReachesBothEngines() =
        runTest(UnconfinedTestDispatcher()) {
            synth.applySettings(piperSettings)
            val say = launch { synth.speak("A long reply") }
            piper.listener.onStart("u1")
            synth.stop()
            say.join()
            assertEquals(1, piper.stops)
            assertEquals(1, system.stops)
        }

    @Test fun switchingBackToSystemUsesSystem() =
        runTest(UnconfinedTestDispatcher()) {
            synth.applySettings(piperSettings)
            synth.applySettings(piperSettings.copy(engine = TtsEngineChoice.SYSTEM))
            system.autoComplete = true
            synth.speak("Hi")
            assertEquals(1, system.spoken.size)
            assertTrue(piper.spoken.isEmpty())
        }

    @Test fun chunkSizeIsTheSystemLimitOrTheShorterPiperCap() {
        assertEquals(TtsEngine.DEFAULT_MAX_INPUT, router.maxInputLength)
        synth.applySettings(piperSettings)
        assertEquals(RoutingTtsEngine.PIPER_MAX_CHUNK, router.maxInputLength)
        installed = false
        assertEquals(TtsEngine.DEFAULT_MAX_INPUT, router.maxInputLength) // not installed: the system voice speaks
    }

    @Test fun aLongReplyOnPiperIsQueuedInOrderInShortChunks() =
        runTest(UnconfinedTestDispatcher()) {
            synth.applySettings(piperSettings)
            piper.autoComplete = true
            val sentence = "This is one fairly ordinary sentence of a long reply. "
            synth.speak(sentence.repeat(20))
            val chunks = piper.spoken.map { it.first }
            assertTrue(chunks.size > 1)
            assertTrue(chunks.all { it.length <= RoutingTtsEngine.PIPER_MAX_CHUNK && it.endsWith(".") })
            assertEquals(sentence.repeat(20).trim(), chunks.joinToString(" "))
        }

    @Test fun aPiperLookupThatThrowsFallsBackToTheSystemVoice() =
        runTest(UnconfinedTestDispatcher()) {
            val throwing = RoutingTtsEngine(system) { throw java.io.IOException("voice marker unreadable") }
            val s = EventedSpeechSynthesizer(throwing)
            s.applySettings(piperSettings)
            system.autoComplete = true
            s.speak("Hi") // no throw
            assertEquals(listOf("Hi"), system.spoken.map { it.first })
            assertEquals(system.maxInputLength, throwing.maxInputLength)
        }
}
