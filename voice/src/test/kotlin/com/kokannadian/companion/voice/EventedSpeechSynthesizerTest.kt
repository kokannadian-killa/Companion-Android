package com.kokannadian.companion.voice

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EventedSpeechSynthesizerTest {
    private val engine = FakeTtsEngine()
    private val synth = EventedSpeechSynthesizer(engine)

    @Test fun speakSuspendsUntilDoneAndEmitsStartThenDone() =
        runTest(UnconfinedTestDispatcher()) {
            val events = mutableListOf<UtteranceEvent>()
            backgroundScope.launch { synth.utteranceEvents.toList(events) }

            val call = async { synth.speak("Hello there.") }
            assertEquals("Hello there.", engine.spoken.single().first)
            assertFalse(call.isCompleted)

            val id = engine.lastId()
            engine.listener.onStart(id)
            assertTrue(synth.isSpeaking.value)
            engine.listener.onDone(id)

            call.await()
            assertFalse(synth.isSpeaking.value)
            assertEquals(listOf(UtteranceEvent.Started(id), UtteranceEvent.Done(id)), events)
        }

    @Test fun stopCompletesPendingSpeakAsInterrupted() =
        runTest(UnconfinedTestDispatcher()) {
            val events = mutableListOf<UtteranceEvent>()
            backgroundScope.launch { synth.utteranceEvents.toList(events) }
            val call = async { synth.speak("A long story") }
            val id = engine.lastId()
            engine.listener.onStart(id)

            synth.stop()

            assertTrue(call.isCompleted)
            assertEquals(1, engine.stops)
            assertFalse(synth.isSpeaking.value)
            assertEquals(UtteranceEvent.Done(id, interrupted = true), events.last())
        }

    @Test fun refusedTextReturnsWithoutEvents() =
        runTest(UnconfinedTestDispatcher()) {
            val events = mutableListOf<UtteranceEvent>()
            backgroundScope.launch { synth.utteranceEvents.toList(events) }
            engine.accept = false
            synth.speak("nope")
            assertTrue(events.isEmpty())
            assertFalse(synth.isSpeaking.value)
        }

    @Test fun engineErrorEndsSpeakAndReportsFailure() =
        runTest(UnconfinedTestDispatcher()) {
            val events = mutableListOf<UtteranceEvent>()
            backgroundScope.launch { synth.utteranceEvents.toList(events) }
            val call = async { synth.speak("oops") }
            val id = engine.lastId()
            engine.listener.onStart(id)
            engine.listener.onError(id)
            call.await()
            assertEquals(UtteranceEvent.Done(id, failed = true), events.last())
        }

    @Test fun cancellingTheCallerStopsSpeech() =
        runTest(UnconfinedTestDispatcher()) {
            val call = launch { synth.speak("cancel me") }
            engine.listener.onStart(engine.lastId())
            call.cancel()
            assertEquals(1, engine.stops)
            assertFalse(synth.isSpeaking.value)
        }

    @Test fun longTextIsSpokenInChunksInOrder() =
        runTest(UnconfinedTestDispatcher()) {
            val small = FakeTtsEngine(maxInputLength = 20).apply { autoComplete = true }
            val s = EventedSpeechSynthesizer(small)
            s.speak("First sentence. Second sentence. Third one.")
            assertEquals(listOf("First sentence.", "Second sentence.", "Third one."), small.spoken.map { it.first })
        }

    @Test fun stopDropsRemainingChunks() =
        runTest(UnconfinedTestDispatcher()) {
            val small = FakeTtsEngine(maxInputLength = 20)
            val s = EventedSpeechSynthesizer(small)
            val call = async { s.speak("First sentence. Second sentence. Third one.") }
            small.listener.onStart(small.lastId())
            s.stop()
            call.await()
            assertEquals(1, small.spoken.size)
        }

    @Test fun lateCallbacksForUnknownIdsAreIgnored() {
        engine.listener.onStart("ghost")
        engine.listener.onDone("ghost")
        assertFalse(synth.isSpeaking.value)
    }

    @Test fun closeShutsDownEngine() {
        synth.close()
        assertEquals(1, engine.shutdowns)
    }

    @Test fun chunkingRespectsLimitAndBoundaries() {
        assertEquals(emptyList<String>(), chunkForTts("   "))
        assertEquals(listOf("hi"), chunkForTts(" hi "))
        assertEquals(listOf("aaaa", "bbbb"), chunkForTts("aaaa bbbb", max = 6))
        assertEquals(listOf("abcde", "fgh"), chunkForTts("abcdefgh", max = 5))
        val text = "word ".repeat(2_000)
        assertTrue(chunkForTts(text, 4000).all { it.length <= 4000 })
        assertEquals(text.trim(), chunkForTts(text, 4000).joinToString(" "))
    }

    /** Lip-sync / TALKING: every chunk has its own Started and Done, and isSpeaking doesn't drop between chunks. */
    @Test fun eachChunkReportsItsOwnEventsAndSpeakingStaysOnBetweenChunks() =
        runTest(UnconfinedTestDispatcher()) {
            val small = FakeTtsEngine(maxInputLength = 20)
            val s = EventedSpeechSynthesizer(small)
            val events = mutableListOf<UtteranceEvent>()
            backgroundScope.launch { s.utteranceEvents.toList(events) }
            val speaking = mutableListOf<Boolean>()
            backgroundScope.launch { s.isSpeaking.toList(speaking) }
            val call = async { s.speak("First sentence. Second sentence.") }
            val first = small.lastId()
            small.listener.onStart(first)
            small.listener.onDone(first)
            assertTrue(s.isSpeaking.value) // the next chunk is queued: still talking
            val second = small.lastId()
            small.listener.onStart(second)
            small.listener.onDone(second)
            call.await()
            assertFalse(s.isSpeaking.value)
            assertEquals(listOf(false, true, false), speaking)
            assertEquals(
                listOf(
                    UtteranceEvent.Started(first),
                    UtteranceEvent.Done(first),
                    UtteranceEvent.Started(second),
                    UtteranceEvent.Done(second),
                ),
                events,
            )
            assertEquals(listOf("First sentence.", "Second sentence."), small.spoken.map { it.first })
        }

    @Test fun chunksSplitAtSentenceEndsIncludingEllipsisAndQuestions() {
        assertEquals(
            listOf("Wait… really?", "Yes! Okay."),
            chunkForTts("Wait… really? Yes! Okay.", max = 14),
        )
        assertEquals(listOf("Ça va ? Oui."), chunkForTts("Ça va ? Oui.", max = 40))
    }
}
