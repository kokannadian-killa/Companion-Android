package com.kokannadian.companion.app.chat

import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.collectEach
import com.kokannadian.companion.core.companion.CompanionRoster
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * ChatSession's settings.active collector (settings.active.collectEach, the :chat helper): one throwing emission (a failing persona load,
 * the switch note, the controller) no longer ends the collector for the rest of the process; later selections apply.
 */
class ChatSessionCollectorGuardTest {
    @Test fun `a throwing persona load falls back and later emissions still load normally`() {
        val applied = mutableListOf<String>()
        runBlocking {
            flowOf(1, 2, 3).collectEach { n ->
                applied +=
                    PersonaPrompt.orFallback(CompanionRoster.default) {
                        if (n == 2) throw IllegalStateException("persona asset missing") else "prompt $n"
                    }
            }
        }
        assertEquals(3, applied.size)
        assertEquals("prompt 1", applied[0])
        assertTrue("fallback keeps the hard rules", applied[1].contains("Hard rules"))
        assertEquals("prompt 3", applied[2])
    }

    @Test fun `a throw while applying one emission skips only that emission`() {
        val applied = mutableListOf<Int>()
        runBlocking {
            flowOf(1, 2, 3, 4).collectEach { n ->
                if (n == 2) throw IllegalArgumentException("switch note failed")
                if (n == 3) throw java.io.IOException("disk")
                applied += n
            }
        }
        assertEquals(listOf(1, 4), applied)
    }

    @Test fun `cancellation is rethrown, not swallowed`() {
        val applied = mutableListOf<Int>()
        try {
            runBlocking {
                flowOf(1, 2, 3).collectEach { n ->
                    if (n == 2) throw CancellationException("stopped")
                    applied += n
                }
            }
            fail("expected CancellationException")
        } catch (e: CancellationException) {
            // the collector stops
        }
        assertEquals(listOf(1), applied)
    }
}
