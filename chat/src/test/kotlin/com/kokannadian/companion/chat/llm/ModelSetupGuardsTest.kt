package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.suspendCoroutine

/** [ModelSetup] with the free-space check, the RAM guard and the loading marker. No network, no native code. */
class ModelSetupGuardsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val bytes = ByteArray(10_000) { (it % 251).toByte() }
    private val spec =
        ModelCatalog.DEFAULT.copy(sizeBytes = bytes.size.toLong(), sha256 = sha(bytes), url = "https://example.invalid/m.gguf")
    private val gib = 1024L * 1024 * 1024

    private class FakeEngine : LlmEngine {
        var config: ModelConfig? = null
        var loads = 0
        var crashOnLoad = false
        var failWith: Throwable? = null
        override val isLoaded get() = config != null

        override suspend fun load(config: ModelConfig) {
            loads++
            // A kill mid-load: the load never returns, so nothing after it runs and the marker stays set (see [dieMidLoad]).
            if (crashOnLoad) suspendCoroutine<Unit> { }
            failWith?.let { throw it }
            this.config = config
        }

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> =
            flow {
                emit("hi")
                replyGate?.await()
            }

        /** Held replies wait here after their first token; never completed = a reply the process died in. */
        var replyGate: CompletableDeferred<Unit>? = null

        override fun cancel() = Unit

        override suspend fun unload() {
            config = null
        }
    }

    private inner class H(
        var free: Long = Long.MAX_VALUE,
        var mem: DeviceMemory? = null,
        var volume: Long = 0L,
        var reserve: (File, Long) -> Long = { _, _ -> 0L },
        val dir: File = tmp.newFolder(),
        val engine: FakeEngine = FakeEngine(),
        version: Long = 0L,
        open: (URL, Long) -> Pair<InputStream, Long> = { _, _ -> ByteArrayInputStream(bytes) to 0L },
    ) {
        var opens = 0

        /** What the chat got from onReady (null after onUnavailable). */
        var chatEngine: LlmEngine? = null
        var unavailable = 0
        val setup =
            ModelSetup(
                dir = dir,
                engine = engine,
                engineAvailable = { true },
                downloader =
                    ModelDownloader { u, f ->
                        opens++
                        open(u, f)
                    },
                onReady = { e, _ -> chatEngine = e },
                onUnavailable = {
                    unavailable++
                    chatEngine = null
                },
                spec = spec,
                backoffMs = { 0L },
                freeBytes = { free },
                volumeBytes = { volume },
                reserveBytes = { d, n -> reserve(d, n) },
                memory = { mem },
                appVersionCode = version,
            )

        fun install() = File(dir, spec.fileName).writeBytes(bytes)

        /** One complete reply from the model the chat has. */
        suspend fun reply() = chatEngine!!.generate("hey", GenerationParams()).toList()

        /** The "process" dies during a reply: it starts, then waits forever and is abandoned, like [dieMidLoad]. */
        fun dieMidReply() {
            engine.replyGate = CompletableDeferred()
            val chat = chatEngine!!
            CoroutineScope(Dispatchers.Unconfined).launch { chat.generate("hey", GenerationParams()).toList() }
        }
    }

    @Test fun `not enough space fails before any network call, says how much, and is not retried`() =
        runTest {
            val h = H(free = StorageCheck.MARGIN_BYTES + bytes.size - 1_000)
            h.setup.download(h.setup.prompt(false)!!.approve())
            val s = h.setup.state.value as ModelState.Failed
            assertEquals(ModelState.Reason.STORAGE, s.reason)
            assertEquals(1_000L, s.shortBytes)
            assertEquals(0, h.opens)
            // after freeing space the user taps Download again and it goes through
            assertNotNull(h.setup.prompt(false))
            h.free = Long.MAX_VALUE
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(ModelState.Ready, h.setup.state.value)
        }

    @Test fun `the system refusing to make the room shows the free-space card and fetches nothing`() =
        runTest {
            val asked = mutableListOf<Long>()
            val h = H()
            h.reserve = { _, needed ->
                asked += needed
                700_000_000L
            }
            h.setup.download(h.setup.prompt(false)!!.approve())
            val s = h.setup.state.value as ModelState.Failed
            assertEquals(ModelState.Reason.STORAGE, s.reason)
            assertEquals(700_000_000L, s.shortBytes)
            assertEquals(0, h.opens)
            assertEquals(listOf(StorageCheck.neededBytes(spec, 0)), asked) // what's left + the margin, once
            assertNotNull(h.setup.prompt(false)) // Download again once space is freed
        }

    @Test fun `a reserve that throws counts as short instead of downloading into a full disk`() =
        runTest {
            val h = H(reserve = { _, _ -> throw SecurityException("no") })
            h.setup.download(h.setup.prompt(false)!!.approve())
            val s = h.setup.state.value as ModelState.Failed
            assertEquals(ModelState.Reason.STORAGE, s.reason)
            assertEquals(1L, s.shortBytes) // storageShort said 0, so at least 1 byte: the card shows "about 0.1 GB"
            assertEquals(0, h.opens)
        }

    @Test fun `a granted reserve goes on to the download with the volume's margin`() =
        runTest {
            val asked = mutableListOf<Long>()
            val h = H(volume = 64_000_000_000L)
            h.reserve = { d, needed ->
                assertEquals(h.dir, d)
                asked += needed
                0L
            }
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(ModelState.Ready, h.setup.state.value)
            assertEquals(1, h.opens)
            assertEquals(listOf(bytes.size + 2_000_000_000L), asked) // 10% = 6.4 GB, capped at 2 GB
        }

    @Test fun `the volume margin applies to the free-space check too`() =
        runTest {
            val h = H(free = 800_000_000L + bytes.size - 1, volume = 8_000_000_000L)
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(1L, (h.setup.state.value as ModelState.Failed).shortBytes)
            assertEquals(0, h.opens)
        }

    @Test fun `a disk that fills up during the download stops with STORAGE instead of retrying`() =
        runTest {
            lateinit var h: H
            h =
                H(open = { _, _ ->
                    h.free = 0 // the disk is now full
                    object : InputStream() {
                        override fun read(): Int = throw IOException("ENOSPC (No space left on device)")
                    } to 0L
                })
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(ModelState.Reason.STORAGE, (h.setup.state.value as ModelState.Failed).reason)
            assertEquals(1, h.opens)
        }

    @Test fun `a phone that can't run it is told so before any download prompt`() =
        runTest {
            val h = H(mem = DeviceMemory(totalBytes = 2 * gib, availBytes = gib, isLowRamDevice = false))
            h.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.TOO_LITTLE_RAM), h.setup.state.value)
            assertNull(h.setup.prompt(false))
            val lowRam = H(mem = DeviceMemory(8 * gib, 4 * gib, isLowRamDevice = true))
            lowRam.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.LOW_RAM_DEVICE), lowRam.setup.state.value)
            assertNull(lowRam.setup.prompt(false))
        }

    @Test fun `low free memory now is not loaded, and Try again loads once memory is free`() =
        runTest {
            val h = H(mem = DeviceMemory(8 * gib, gib / 2, isLowRamDevice = false))
            h.install()
            h.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.LOW_MEMORY_NOW), h.setup.state.value)
            assertEquals(0, h.engine.loads)
            h.mem = DeviceMemory(8 * gib, 3 * gib, isLowRamDevice = false)
            h.setup.retryLoad()
            assertEquals(ModelState.Ready, h.setup.state.value)
        }

    @Test fun `the context length adapts to free memory and mmap stays on`() =
        runTest {
            val tight = H(mem = DeviceMemory(8 * gib, 1_500_000_000L, isLowRamDevice = false)).also { it.install() }
            tight.setup.start()
            assertEquals(3072, tight.engine.config!!.contextLength)
            assertTrue(tight.engine.config!!.useMmap)
            val roomy = H(mem = DeviceMemory(8 * gib, 3 * gib, isLowRamDevice = false)).also { it.install() }
            roomy.setup.start()
            assertEquals(4096, roomy.engine.config!!.contextLength)
        }

    @Test fun `a load that killed the app is not repeated on its own, and twice means can't run`() =
        runTest {
            val dir = tmp.newFolder()
            val first = H(dir = dir).also { it.install() }
            first.engine.crashOnLoad = true
            dieMidLoad { first.setup.start() } // the "process" dies mid-load
            assertEquals(1, LoadMarker(dir).unfinished)

            // next launch: no automatic load, a Try again instead
            val second = H(dir = dir)
            second.engine.crashOnLoad = true
            second.setup.start()
            assertEquals(ModelState.Reason.LOAD, (second.setup.state.value as ModelState.Failed).reason)
            assertEquals(0, second.engine.loads)
            dieMidLoad { second.setup.retryLoad() } // the user tries again and it dies again

            val third = H(dir = dir)
            third.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), third.setup.state.value)
            third.setup.retryLoad()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), third.setup.state.value)
            assertEquals(0, third.engine.loads)
        }

    @Test fun `a Try again that loads and answers clears the marker, so the next launch loads on its own`() =
        runTest {
            val dir = tmp.newFolder()
            val first = H(dir = dir, version = 7).also { it.install() }
            first.engine.crashOnLoad = true
            dieMidLoad { first.setup.start() } // dies mid-load once

            val second = H(dir = dir, version = 7)
            second.setup.start()
            assertEquals(ModelState.Reason.LOAD, (second.setup.state.value as ModelState.Failed).reason)
            second.setup.retryLoad() // this time it works
            assertEquals(ModelState.Ready, second.setup.state.value)
            assertEquals(1, LoadMarker(dir, 7).unfinished) // the earlier death still counts until a first reply completes
            second.reply()
            assertEquals(0, LoadMarker(dir, 7).unfinished)

            val third = H(dir = dir, version = 7)
            third.setup.start()
            assertEquals(ModelState.Ready, third.setup.state.value)
            assertEquals(1, third.engine.loads)
        }

    @Test fun `an app update clears can't run after two crashed loads and tries once more`() =
        runTest {
            val dir = tmp.newFolder()
            repeat(LoadMarker.MAX_CRASHES) {
                val h = H(dir = dir, version = 7).also { it.install() }
                h.engine.crashOnLoad = true
                dieMidLoad { h.setup.retryLoad() }
            }
            val same = H(dir = dir, version = 7)
            same.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), same.setup.state.value)

            val updated = H(dir = dir, version = 8) // new versionCode
            updated.setup.start()
            assertEquals(ModelState.Ready, updated.setup.state.value)
            assertEquals(1, updated.engine.loads)
            assertEquals(0, LoadMarker(dir, 8).unfinished)
            updated.reply()
            assertEquals(0, LoadMarker(dir, 8).unfinished)
        }

    @Test fun `a normal load failure doesn't count as a crash`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            val failing =
                object : LlmEngine by h.engine {
                    override suspend fun load(config: ModelConfig) = throw LlmException("bad file")
                }
            val s =
                ModelSetup(dir, failing, { true }, ModelDownloader { _, _ -> throw IOException() }, { _, _ -> }, {}, spec = spec)
            s.start()
            assertEquals(ModelState.Reason.LOAD, (s.state.value as ModelState.Failed).reason)
            assertEquals(0, LoadMarker(dir).unfinished)
        }

    @Test fun `an Error from the native load is a normal failure - Failed, marker cleared, Try again works`() =
        runTest {
            listOf(OutOfMemoryError("Failed to allocate"), UnsatisfiedLinkError("nativeLoad"), StackOverflowError()).forEach { err ->
                val dir = tmp.newFolder()
                var unavailable = 0
                val h = H(dir = dir).also { it.install() }
                val s =
                    ModelSetup(
                        dir,
                        h.engine,
                        { true },
                        ModelDownloader { _, _ -> throw IOException() },
                        { _, _ -> },
                        { unavailable++ },
                        spec = spec,
                    )
                h.engine.failWith = err
                s.start()
                val failed = s.state.value as ModelState.Failed
                assertEquals(ModelState.Reason.LOAD, failed.reason)
                assertEquals(err.message ?: err.javaClass.simpleName, failed.detail)
                assertEquals(0, LoadMarker(dir).unfinished) // came back, so not counted as a crash
                assertEquals(1, unavailable)
                h.engine.failWith = null
                s.retryLoad() // the lock was released and Try again loads
                assertEquals(ModelState.Ready, s.state.value)
            }
        }

    @Test fun `cancelling a load propagates and clears the marker, as before`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            val hanging =
                object : LlmEngine by h.engine {
                    override suspend fun load(config: ModelConfig) = awaitCancellation()
                }
            val s = ModelSetup(dir, hanging, { true }, ModelDownloader { _, _ -> throw IOException() }, { _, _ -> }, {}, spec = spec)
            val job = launch { s.start() }
            runCurrent()
            assertEquals(ModelState.Loading, s.state.value)
            assertEquals(1, LoadMarker(dir).unfinished)
            job.cancel()
            job.join()
            assertTrue(job.isCancelled)
            assertEquals(0, LoadMarker(dir).unfinished)
            assertTrue(s.state.value !is ModelState.Failed) // a cancel is not a failure
        }

    @Test fun `onReady throwing unloads the model, so Try again really reloads and hands the chat a loaded backend`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            var readyThrows = true
            var unavailable = 0
            val handedOver = mutableListOf<LlmEngine>()
            val s =
                ModelSetup(
                    dir,
                    h.engine,
                    { true },
                    ModelDownloader { _, _ -> throw IOException() },
                    { e, _ ->
                        if (readyThrows) throw IllegalStateException("switch failed")
                        handedOver += e
                    },
                    { unavailable++ },
                    spec = spec,
                )
            s.start()
            val failed = s.state.value as ModelState.Failed
            assertEquals(ModelState.Reason.LOAD, failed.reason)
            assertEquals("switch failed", failed.detail)
            assertTrue(!h.engine.isLoaded) // released, not left loaded behind an Echo chat
            assertEquals(0, LoadMarker(dir).unfinished)
            assertEquals(1, unavailable)
            readyThrows = false
            s.retryLoad()
            assertEquals(ModelState.Ready, s.state.value)
            assertEquals(2, h.engine.loads) // a real second load, not the stale "already loaded" shortcut
            assertEquals(1, handedOver.size)
            assertTrue(handedOver.single().isLoaded)
        }

    @Test fun `a throwing unload after a failed load is dropped - still Failed, marker cleared`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            val badUnload =
                object : LlmEngine by h.engine {
                    override suspend fun unload() = throw IllegalStateException("free failed")
                }
            val s =
                ModelSetup(
                    dir,
                    badUnload,
                    { true },
                    ModelDownloader { _, _ -> throw IOException() },
                    { _, _ -> throw IllegalStateException("switch failed") },
                    {},
                    spec = spec,
                )
            s.start()
            assertEquals("switch failed", (s.state.value as ModelState.Failed).detail)
            assertEquals(0, LoadMarker(dir).unfinished)
        }

    /** [h]'s engine whose [LlmEngine.unload] throws and leaves the model loaded (isLoaded stays true). */
    private fun stuckUnload(h: H) =
        object : LlmEngine by h.engine {
            var unloads = 0

            override suspend fun unload() {
                unloads++
                throw IllegalStateException("free failed")
            }
        }

    @Test fun `onReady throws, then unload throws - Try again really reloads and hands the chat a loaded backend`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            val engine = stuckUnload(h)
            var readyThrows = true
            var unavailable = 0
            val handedOver = mutableListOf<LlmEngine>()
            val s =
                ModelSetup(
                    dir,
                    engine,
                    { true },
                    ModelDownloader { _, _ -> throw IOException() },
                    { e, _ ->
                        if (readyThrows) throw IllegalStateException("switch failed")
                        handedOver += e
                    },
                    { unavailable++ },
                    spec = spec,
                )
            s.start()
            assertEquals("switch failed", (s.state.value as ModelState.Failed).detail)
            assertEquals(1, engine.unloads)
            assertTrue(engine.isLoaded) // the release threw: the engine still says loaded, but the chat is on Echo
            assertEquals(1, unavailable)
            assertTrue(handedOver.isEmpty())
            readyThrows = false
            s.retryLoad()
            assertEquals(ModelState.Ready, s.state.value)
            assertEquals(2, h.engine.loads) // a real reload, not "already loaded"
            assertEquals(1, handedOver.size) // and the chat got the model this time
            assertTrue(handedOver.single().isLoaded)
            assertEquals(0, LoadMarker(dir).unfinished)
            handedOver.single().generate("hey", GenerationParams()).toList()
            assertEquals(0, LoadMarker(dir).unfinished)
        }

    @Test fun `an engine still reporting loaded after a throwing unload never short-circuits Try again or start to Ready`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            val engine = stuckUnload(h)
            val s =
                ModelSetup(
                    dir,
                    engine,
                    { true },
                    ModelDownloader { _, _ -> throw IOException() },
                    { _, _ -> throw IllegalStateException("switch failed") },
                    {},
                    spec = spec,
                )
            s.start()
            assertTrue(engine.isLoaded)
            s.retryLoad() // onReady still fails: an honest Failed again, after a real load
            assertEquals(ModelState.Reason.LOAD, (s.state.value as ModelState.Failed).reason)
            assertEquals(2, h.engine.loads)
            s.start() // the start path doesn't trust isLoaded either
            assertTrue(s.state.value is ModelState.Failed)
            assertEquals(3, h.engine.loads)
            // and if the reload itself fails, it's Failed with that reason, never Ready
            h.engine.failWith = OutOfMemoryError("Failed to allocate")
            s.retryLoad()
            assertEquals("Failed to allocate", (s.state.value as ModelState.Failed).detail)
            assertEquals(0, LoadMarker(dir).unfinished)
        }

    @Test fun `after a successful load Try again and start still report Ready without reloading`() =
        runTest {
            val h = H().also { it.install() }
            h.setup.start()
            assertEquals(ModelState.Ready, h.setup.state.value)
            h.setup.retryLoad()
            h.setup.start()
            assertEquals(ModelState.Ready, h.setup.state.value)
            assertEquals(1, h.engine.loads)
        }

    @Test fun `the marker is set only while the first reply generates, clears when it completes, and later replies don't set it`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            h.setup.start()
            assertEquals(ModelState.Ready, h.setup.state.value)
            assertEquals(0, LoadMarker(dir).unfinished) // loaded and idle: not set

            h.engine.replyGate = CompletableDeferred()
            val first = launch { h.reply() }
            runCurrent()
            assertEquals(1, LoadMarker(dir).unfinished) // the first reply is generating
            h.engine.replyGate!!.complete(Unit)
            first.join()
            assertEquals(0, LoadMarker(dir).unfinished)

            h.engine.replyGate = CompletableDeferred()
            val second = launch { h.reply() }
            runCurrent()
            assertEquals(0, LoadMarker(dir).unfinished) // later replies don't set it
            h.engine.replyGate!!.complete(Unit)
            second.join()
            assertEquals(0, LoadMarker(dir).unfinished)
        }

    @Test fun `a background kill after the load, before the first message, doesn't count`() =
        runTest {
            val dir = tmp.newFolder()
            val first = H(dir = dir).also { it.install() }
            first.setup.start()
            assertEquals(ModelState.Ready, first.setup.state.value)
            // killed while idle in the background: nothing else runs
            val next = H(dir = dir)
            next.setup.start()
            assertEquals(ModelState.Ready, next.setup.state.value) // loads on its own again
            assertEquals(1, next.engine.loads)
            assertEquals(0, LoadMarker(dir).unfinished)
        }

    @Test fun `a first reply that errors or is cancelled still clears the marker - the process survived it`() =
        runTest {
            for (mode in listOf("throw", "cancel")) {
                val dir = tmp.newFolder()
                val h = H(dir = dir).also { it.install() }
                val engine =
                    object : LlmEngine by h.engine {
                        override fun generate(
                            prompt: String,
                            params: GenerationParams,
                        ): Flow<String> =
                            flow {
                                emit("hi")
                                if (mode == "throw") throw LlmException("native error") else awaitCancellation()
                            }
                    }
                var chat: LlmEngine? = null
                val s =
                    ModelSetup(
                        dir,
                        engine,
                        { true },
                        ModelDownloader { _, _ -> throw IOException() },
                        { e, _ -> chat = e },
                        {},
                        spec = spec,
                    )
                s.start()
                if (mode == "throw") {
                    assertTrue(runCatching { chat!!.generate("hey", GenerationParams()).toList() }.isFailure)
                } else {
                    val job = launch { chat!!.generate("hey", GenerationParams()).toList() }
                    runCurrent()
                    assertEquals(1, LoadMarker(dir).unfinished)
                    job.cancel()
                    job.join()
                }
                assertEquals(mode, 0, LoadMarker(dir).unfinished)
            }
        }

    @Test fun `a kill during the first reply counts, and repeated ones reach can't run`() =
        runTest {
            val dir = tmp.newFolder()
            val first = H(dir = dir).also { it.install() }
            first.setup.start()
            assertEquals(ModelState.Ready, first.setup.state.value)
            first.dieMidReply()
            assertEquals(1, LoadMarker(dir).unfinished)

            val second = H(dir = dir)
            second.setup.start()
            assertEquals(ModelState.Reason.LOAD, (second.setup.state.value as ModelState.Failed).reason)
            assertEquals(0, second.engine.loads)
            second.setup.retryLoad()
            assertEquals(ModelState.Ready, second.setup.state.value)
            assertEquals(1, LoadMarker(dir).unfinished) // the load worked; the earlier death still counts
            second.dieMidReply()
            assertEquals(LoadMarker.MAX_CRASHES, LoadMarker(dir).unfinished)

            val third = H(dir = dir)
            third.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), third.setup.state.value)
            third.setup.retryLoad()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), third.setup.state.value)
            assertEquals(0, third.engine.loads)
        }

    @Test fun `a reply on an older load doesn't take the newer load's first reply`() =
        runTest {
            val dir = tmp.newFolder()
            val h = H(dir = dir).also { it.install() }
            h.setup.start()
            val old = h.chatEngine!!
            assertTrue(h.setup.onTrimMemory(ModelSetup.TRIM_MEMORY_COMPLETE))
            h.setup.retryLoad()
            assertEquals(ModelState.Ready, h.setup.state.value)
            old.generate("hey", GenerationParams()).toList() // the fake answers even unloaded: only the load id matters here
            assertEquals(0, LoadMarker(dir).unfinished)
            h.dieMidReply() // so the new load's first reply is still to come, and it counts
            assertEquals(1, LoadMarker(dir).unfinished)
        }

    @Test fun `trim memory at running critical and complete unloads and the chat falls back, other levels don't`() =
        runTest {
            val keeps = listOf(5, 10, 20, 40, 60) // RUNNING_MODERATE, RUNNING_LOW, UI_HIDDEN, BACKGROUND, MODERATE
            for (level in listOf(ModelSetup.TRIM_MEMORY_RUNNING_CRITICAL, ModelSetup.TRIM_MEMORY_COMPLETE)) {
                val dir = tmp.newFolder()
                val h = H(dir = dir).also { it.install() }
                h.setup.start()
                for (k in keeps) assertFalse(h.setup.onTrimMemory(k))
                assertTrue(h.engine.isLoaded)
                assertEquals(ModelState.Ready, h.setup.state.value)
                assertEquals(0, h.unavailable)

                assertTrue(h.setup.onTrimMemory(level))
                assertFalse(h.engine.isLoaded)
                assertEquals(1, h.unavailable)
                assertNull(h.chatEngine)
                assertEquals(ModelState.CantRun(CantRunReason.LOW_MEMORY_NOW), h.setup.state.value)
                assertEquals(0, LoadMarker(dir).unfinished) // released on purpose: not a crash
                assertFalse(h.setup.onTrimMemory(level)) // nothing left to release

                h.setup.retryLoad() // Try again on the low-memory card
                assertEquals(ModelState.Ready, h.setup.state.value)
                assertEquals(2, h.engine.loads)
            }
            assertTrue(ModelSetup.unloadsOnTrim(15) && ModelSetup.unloadsOnTrim(80))
            assertFalse(ModelSetup.unloadsOnTrim(60) || ModelSetup.unloadsOnTrim(10))
        }

    @Test(timeout = 30_000)
    fun `trim memory unloads the real engine through its handle lock while a reply runs`() =
        runBlocking {
            val native = LlamaHandleLockTest.FakeNative()
            val engine = LlamaCppEngine(native)
            val dir = tmp.newFolder()
            File(dir, spec.fileName).writeBytes(bytes)
            var chat: LlmEngine? = null
            val s =
                ModelSetup(dir, engine, { true }, ModelDownloader { _, _ -> throw IOException() }, { e, _ -> chat = e }, {}, spec = spec)
            s.start()
            assertEquals(ModelState.Ready, s.state.value)
            val reply = async(Dispatchers.Default) { runCatching { chat!!.generate("hey", GenerationParams()).toList() } }
            assertTrue(native.entered.await(10, TimeUnit.SECONDS))
            assertTrue(withTimeout(20_000) { s.onTrimMemory(ModelSetup.TRIM_MEMORY_RUNNING_CRITICAL) })
            withTimeout(20_000) { reply.await() }
            assertFalse(engine.isLoaded)
            assertEquals(emptyList<String>(), native.misuse.toList())
        }

    /**
     * The "process" dies mid-load: [block] runs until the fake load suspends forever and is then abandoned (never resumed,
     * never cancelled), so nothing after the load runs, the same as a kill. The next [H] on the same dir is the next launch.
     */
    private fun dieMidLoad(block: suspend () -> Unit) {
        CoroutineScope(Dispatchers.Unconfined).launch { block() }
    }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
