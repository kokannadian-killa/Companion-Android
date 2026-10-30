package com.kokannadian.companion.voice

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EventedSpeechRecognizerTest {
    private val engine = FakeRecognizerEngine()
    private val stt = EventedSpeechRecognizer(engine)

    @Test fun returnsTrimmedTranscript() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { stt.listenOnce() }
            assertEquals(1, engine.starts)
            engine.callback!!.onResult("  set a timer for ten minutes ")
            assertEquals("set a timer for ten minutes", heard.await())
        }

    @Test fun partialsAreExposedThenCleared() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { stt.listenOnce() }
            engine.callback!!.onPartial("set a")
            assertEquals("set a", stt.partialTranscript.value)
            engine.callback!!.onResult("set a timer")
            heard.await()
            assertEquals("", stt.partialTranscript.value)
        }

    @Test fun nothingHeardIsNull() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { stt.listenOnce() }
            engine.callback!!.onFailure(RecognitionFailure.NOTHING_HEARD)
            assertNull(heard.await())
        }

    @Test fun blankResultIsNull() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { stt.listenOnce() }
            engine.callback!!.onResult("   ")
            assertNull(heard.await())
        }

    @Test fun permissionErrorThrows() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { runCatching { stt.listenOnce() } }
            engine.callback!!.onFailure(RecognitionFailure.NO_PERMISSION)
            val e = heard.await().exceptionOrNull()
            if (e !is RecognitionException) fail("expected RecognitionException, got $e")
            assertEquals(RecognitionFailure.NO_PERMISSION, (e as RecognitionException).failure)
        }

    @Test fun cancelReturnsNullAndIgnoresLateResult() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { stt.listenOnce() }
            val cb = engine.callback!!
            stt.cancel()
            assertEquals(1, engine.cancels)
            cb.onResult("too late")
            assertNull(heard.await())
        }

    @Test fun stopListeningAsksEngineForFinalResult() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { stt.listenOnce() }
            stt.stopListening()
            assertEquals(1, engine.stopListeningCalls)
            engine.callback!!.onResult("hello")
            assertEquals("hello", heard.await())
        }

    @Test fun stopListeningWhenIdleDoesNothing() {
        stt.stopListening()
        assertEquals(0, engine.stopListeningCalls)
    }

    @Test fun newSessionCancelsPrevious() =
        runTest(UnconfinedTestDispatcher()) {
            val first = async { stt.listenOnce() }
            val firstCb = engine.callback!!
            val second = async { stt.listenOnce() }
            assertNull(first.await())
            firstCb.onResult("stale")
            engine.callback!!.onResult("fresh")
            assertEquals("fresh", second.await())
            assertEquals(2, engine.starts)
        }

    @Test fun cancellingCallerCancelsEngine() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { stt.listenOnce() }
            heard.cancel()
            assertTrue(engine.cancels >= 1)
        }

    @Test fun closeDestroysEngine() {
        stt.close()
        assertTrue(engine.destroyed)
    }
}
