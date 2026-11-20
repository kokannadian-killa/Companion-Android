package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The native handle is never used after it is freed: unload (and a reload) wait for a generate or countTokens in
 * progress, after asking a generation to stop, and later calls see "not loaded". Gates and latches, no sleeps.
 */
class LlamaHandleLockTest {
    /**
     * Records any use of a freed or unknown handle; generate and countTokens can be held at a gate. Also used by
     * ModelSetupGuardsTest (trim memory through the real engine).
     */
    internal class FakeNative : NativeLlama {
        override val isAvailable = true
        private var next = 1L
        val alive: MutableSet<Long> = ConcurrentHashMap.newKeySet()
        private val cancelled = ConcurrentHashMap<Long, Boolean>()
        val misuse: MutableList<String> = Collections.synchronizedList(mutableListOf())

        /** Counted down when generate / countTokens enter native code. */
        @Volatile var entered = CountDownLatch(1)

        /** Generate and countTokens wait here once entered (open by default). */
        @Volatile var gate = CountDownLatch(0)

        /** Counted down on each cancel. */
        @Volatile var cancelSeen = CountDownLatch(1)

        private fun use(
            h: Long,
            what: String,
        ) {
            if (h !in alive) misuse += "$what on freed handle $h"
        }

        override fun load(
            path: String,
            nCtx: Int,
            nThreads: Int,
            nBatch: Int,
            useMmap: Boolean,
        ): Long = synchronized(this) { next++ }.also { alive += it }

        override fun countTokens(
            handle: Long,
            text: ByteArray,
        ): Int {
            use(handle, "countTokens")
            entered.countDown()
            gate.await(5, TimeUnit.SECONDS)
            use(handle, "countTokens (after the wait)")
            return text.size
        }

        override fun cancel(handle: Long) {
            use(handle, "cancel")
            cancelled[handle] = true
            cancelSeen.countDown()
        }

        override fun generate(
            handle: Long,
            prompt: ByteArray,
            maxTokens: Int,
            temperature: Float,
            topP: Float,
            minP: Float,
            repeatPenalty: Float,
            seed: Int,
            callback: LlamaNative.TokenCallback,
        ): Int {
            use(handle, "generate")
            entered.countDown()
            gate.await(5, TimeUnit.SECONDS)
            cancelled[handle] = false // like nativeGenerate: the flag is reset as a generation starts
            var n = 0
            val start = System.nanoTime()
            // Endless unless stopped: the cancel flag (checked per token) or the callback saying stop. A token every
            // millisecond or so (a phone takes tens), so a busy machine can't pile up millions of them before a stop lands.
            while (cancelled[handle] != true) {
                use(handle, "generate token")
                if (!callback.onToken("x".toByteArray())) break
                n++
                Thread.sleep(1)
                if (System.nanoTime() - start > 15_000_000_000L) {
                    misuse += "generation never stopped"
                    break
                }
            }
            return n
        }

        override fun unload(handle: Long) {
            use(handle, "unload")
            alive -= handle
        }
    }

    private val model = File.createTempFile("model", ".gguf").apply { deleteOnExit() }
    private val config = ModelConfig(model.path, contextLength = 4096)

    private fun bounded(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) =
        runBlocking { withTimeout(20_000) { block() } } // a deadlock fails here instead of hanging the build

    @Test(timeout = 30_000)
    fun `unload during a generation stops it, then frees the handle, with no use after free`() =
        bounded {
            val native = FakeNative()
            val engine = LlamaCppEngine(native)
            engine.load(config)
            val reply = async(Dispatchers.Default) { runCatching { engine.generate("hi", GenerationParams()).toList() } }
            withContext(Dispatchers.IO) { native.entered.await() }
            engine.unload()
            reply.await()
            assertFalse(engine.isLoaded)
            assertNull(engine.contextLength)
            assertTrue(native.alive.isEmpty())
            assertEquals(emptyList<String>(), native.misuse)
        }

    @Test(timeout = 30_000)
    fun `unload issued before the native side resets its cancel flag still stops the generation`() =
        bounded {
            val native = FakeNative().apply { gate = CountDownLatch(1) }
            val engine = LlamaCppEngine(native)
            engine.load(config)
            val reply = async(Dispatchers.Default) { runCatching { engine.generate("hi", GenerationParams()).toList() } }
            withContext(Dispatchers.IO) { native.entered.await() }
            val unloading = launch(Dispatchers.IO) { engine.unload() }
            withContext(Dispatchers.IO) { native.cancelSeen.await() } // unload asked to stop, and now waits for the lock
            assertTrue("unload waits while generate is in native code", unloading.isActive)
            native.gate.countDown() // generate goes on and clears the cancel flag; the token callback stops it
            unloading.join()
            reply.await()
            assertTrue(native.alive.isEmpty())
            assertEquals(emptyList<String>(), native.misuse)
        }

    @Test(timeout = 30_000)
    fun `unload waits for a countTokens in progress and later calls return null`() =
        bounded {
            val native = FakeNative().apply { gate = CountDownLatch(1) }
            val engine = LlamaCppEngine(native)
            engine.load(config)
            val count = async(Dispatchers.Default) { engine.countTokens("hello") }
            withContext(Dispatchers.IO) { native.entered.await() }
            val unloading = launch(Dispatchers.IO) { engine.unload() }
            withContext(Dispatchers.IO) { native.cancelSeen.await(2, TimeUnit.SECONDS) }
            assertTrue("the handle can't be freed under countTokens", unloading.isActive)
            native.gate.countDown()
            assertEquals(5, count.await())
            unloading.join()
            assertNull(engine.countTokens("hello"))
            assertEquals(emptyList<String>(), native.misuse)
        }

    @Test(timeout = 30_000)
    fun `generate after unload reports not loaded without touching native code`() =
        bounded {
            val native = FakeNative()
            val engine = LlamaCppEngine(native)
            engine.load(config)
            engine.unload()
            val e = runCatching { engine.generate("hi", GenerationParams()).toList() }.exceptionOrNull()
            assertTrue(e is LlmException)
            assertEquals(1L, native.entered.count) // never entered
            assertEquals(emptyList<String>(), native.misuse)
        }

    @Test(timeout = 30_000)
    fun `load, unload, load again works on the new handle, and a reload stops a running generation`() =
        bounded {
            val native = FakeNative()
            val engine = LlamaCppEngine(native)
            engine.load(config)
            engine.unload()
            engine.load(config)
            assertTrue(engine.isLoaded)
            assertEquals(4096, engine.contextLength)
            assertEquals(5, engine.countTokens("hello"))
            val reply = async(Dispatchers.Default) { runCatching { engine.generate("hi", GenerationParams()).toList() } }
            withContext(Dispatchers.IO) { native.entered.await() }
            engine.load(config.copy(contextLength = 3072)) // frees the old handle itself, never through a locked unload
            reply.await()
            assertEquals(3072, engine.contextLength)
            assertEquals(1, native.alive.size)
            assertEquals(emptyList<String>(), native.misuse)
        }

    @Test(timeout = 30_000)
    fun `cancelling the caller stops the native generation, and unload is then immediate`() =
        bounded {
            val native = FakeNative()
            val engine = LlamaCppEngine(native)
            engine.load(config)
            val collector = launch(Dispatchers.Default) { engine.generate("hi", GenerationParams()).collect { } }
            withContext(Dispatchers.IO) { native.entered.await() }
            collector.cancel(CancellationException("user left"))
            collector.join()
            assertTrue(collector.isCancelled)
            // The join returned, so the native call has returned too (the flow waits for it): stopped by the native cancel
            // flag or by the token callback, whichever came first. Nothing holds the read lock now.
            assertFalse(engine.isBusy)
            engine.unload()
            assertFalse(engine.isLoaded)
            assertEquals(emptyList<String>(), native.misuse)
        }
}
