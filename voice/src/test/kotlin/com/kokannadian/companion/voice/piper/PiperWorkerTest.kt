package com.kokannadian.companion.voice.piper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** PiperTtsEngine's worker: speak during or after shutdown is a safe no-op, and nothing runs after the release. */
class PiperWorkerTest {
    private fun newWorker() = Executors.newSingleThreadExecutor()

    @Test fun submitAfterCloseIsANoOpNotAThrow() {
        val executor = newWorker()
        val worker = PiperWorker(executor)
        val released = CountDownLatch(1)
        worker.close { released.countDown() }
        assertTrue(worker.isClosed)
        var ran = false
        assertFalse(worker.submit { ran = true })
        assertTrue(released.await(5, TimeUnit.SECONDS))
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        assertFalse(ran)
    }

    @Test fun closeIsIdempotentAndReleasesOnce() {
        val executor = newWorker()
        val worker = PiperWorker(executor)
        val releases = AtomicInteger()
        repeat(3) { worker.close { releases.incrementAndGet() } }
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        assertEquals(1, releases.get())
    }

    @Test fun anAlreadyStoppedExecutorDoesNotThrow() {
        val executor = newWorker().also { it.shutdown() }
        val worker = PiperWorker(executor)
        assertFalse(worker.submit {})
        worker.close { error("can't run on a stopped executor") }
        assertTrue(worker.isClosed)
    }

    @Test fun speakRacingShutdownNeverThrowsAndNothingRunsAfterTheRelease() {
        repeat(50) {
            val executor = newWorker()
            val worker = PiperWorker(executor)
            val released = AtomicBoolean(false)
            val afterRelease = AtomicInteger()
            val errors = Collections.synchronizedList(mutableListOf<Throwable>())
            val go = CountDownLatch(1)
            val speakers =
                List(4) {
                    Thread {
                        go.await()
                        repeat(200) {
                            try {
                                worker.submit { if (released.get()) afterRelease.incrementAndGet() }
                            } catch (t: Throwable) {
                                errors += t
                            }
                        }
                    }.apply { start() }
                }
            go.countDown()
            worker.close { released.set(true) }
            speakers.forEach { it.join(5_000) }
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
            assertTrue("speak during shutdown threw: $errors", errors.isEmpty())
            assertTrue(released.get())
            assertEquals("a task ran after the native voice was released", 0, afterRelease.get())
        }
    }
}
