package com.kokannadian.companion.app.chat

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** QA item 2: a Send tapped during a reply waits, then sends when the reply is done; only the newest Send counts. */
@OptIn(ExperimentalCoroutinesApi::class)
class HeldSendTest {
    @Test fun `a held Send waits for the reply, then goes`() =
        runTest {
            val busy = MutableStateFlow(true)
            val held = HeldSend(busy)
            val t = held.ticket()
            val result = async { held.awaitReplyDone(t) }
            runCurrent()
            assertFalse("still waiting while the companion replies", result.isCompleted)
            busy.value = false
            runCurrent()
            assertTrue(result.await())
        }

    @Test fun `a later Send replaces the held one, so only the newest text is sent`() =
        runTest {
            val busy = MutableStateFlow(true)
            val held = HeldSend(busy)
            val first = held.ticket()
            val a = async { held.awaitReplyDone(first) }
            val second = held.ticket()
            val b = async { held.awaitReplyDone(second) }
            runCurrent()
            busy.value = false
            runCurrent()
            assertEquals(listOf(false, true), listOf(a.await(), b.await()))
        }

    @Test fun `a crisis Send in between drops the held message`() =
        runTest {
            val busy = MutableStateFlow(true)
            val held = HeldSend(busy)
            val hi = held.ticket()
            val waiting = async { held.awaitReplyDone(hi) }
            held.ticket() // the crisis message: never held (ChatSession.submit), but it takes the newest ticket
            runCurrent()
            busy.value = false
            runCurrent()
            assertFalse("hi is not sent after the crisis card", waiting.await())
        }

    @Test fun `with no reply in progress it goes at once`() =
        runTest {
            val held = HeldSend(MutableStateFlow(false))
            assertTrue(held.awaitReplyDone(held.ticket()))
        }
}
