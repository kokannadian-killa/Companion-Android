package com.kokannadian.companion.voice.android

import com.kokannadian.companion.voice.RecognitionFailure
import com.kokannadian.companion.voice.RecognizerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** AndroidRecognizerEngine's main-thread calls: a framework throw ends the session normally instead of crashing. */
class RecognizerCallsTest {
    private class Recording : RecognizerEngine.Callback {
        val events = mutableListOf<String>()

        override fun onReady() {
            events += "ready"
        }

        override fun onResult(text: String?) {
            events += "result:$text"
        }

        override fun onFailure(failure: RecognitionFailure) {
            events += "failure:$failure"
        }
    }

    @Test fun frameworkRuntimeExceptionsGoToTheFailurePath() {
        listOf(
            SecurityException("mic blocked by device policy"),
            IllegalStateException("recognizer service gone"),
            RuntimeException("binder died"),
        ).forEach { t ->
            var caught: RuntimeException? = null
            val started =
                RecognizerCalls.guard({
                    caught = it
                    false
                }) { throw t }
            assertFalse(started)
            assertEquals(t, caught)
        }
        assertTrue(RecognizerCalls.guard({ false }) { true })
    }

    @Test fun fatalErrorsAreNotSwallowed() {
        try {
            RecognizerCalls.guard({ fail("not a framework exception") }) { throw OutOfMemoryError("test") }
            fail("must propagate")
        } catch (_: OutOfMemoryError) {
            // expected
        }
    }

    @Test fun aSessionEndsExactlyOnce() {
        val r = Recording()
        val once = OnceCallback(r)
        once.onReady()
        once.onFailure(RecognitionFailure.ENGINE_ERROR) // a guarded call threw
        once.onResult("late") // the broken recognizer answers anyway
        once.onFailure(RecognitionFailure.NOTHING_HEARD)
        once.onReady()
        assertEquals(listOf("ready", "failure:ENGINE_ERROR"), r.events)
        assertTrue(once.ended)
    }

    @Test fun everyRecognizerCallInTheEngineIsGuarded() {
        val src = File("src/main/kotlin/com/kokannadian/companion/voice/android/AndroidRecognizerEngine.kt").readText()
        // start/fallback (create + startListening), stopListening, cancel and destroy each go through the guard.
        listOf(
            "RecognizerCalls.guard({ false }) {\n                    val r = recognizer ?: createRecognizer()",
            "}) { recognizer?.stopListening() }",
            "RecognizerCalls.guard({ dropRecognizer() }) { recognizer?.cancel() }",
            "RecognizerCalls.guard({}) { r?.destroy() }",
            "val fallback = createRecognizer(preferOnDevice = false) ?: return@guard false",
            "if (!started) failSession(id, once)",
            "callback.onFailure(RecognitionFailure.ENGINE_ERROR)",
        ).forEach { assertTrue(it, src.contains(it)) }
        // No raw recognizer call outside a guard: each framework call appears exactly once, in the lines above.
        assertEquals("start + the language fallback", 2, Regex("\\.startListening\\(intent\\(\\)\\)").findAll(src).count())
        assertEquals(1, Regex("\\.destroy\\(\\)").findAll(src).count())
        assertEquals(1, Regex("\\.cancel\\(\\)").findAll(src).count())
        assertEquals(1, Regex("\\.stopListening\\(\\)").findAll(src).count())
        assertFalse(src.contains("Log."))
    }
}
