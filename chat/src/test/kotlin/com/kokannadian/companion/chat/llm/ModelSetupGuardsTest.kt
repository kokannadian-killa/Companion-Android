package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
        override val isLoaded get() = config != null

        override suspend fun load(config: ModelConfig) {
            loads++
            if (crashOnLoad) throw Error("simulated process death") // escapes like a kill: the marker isn't cleared
            this.config = config
        }

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> = flowOf("hi")

        override fun cancel() = Unit

        override suspend fun unload() {
            config = null
        }
    }

    private inner class H(
        var free: Long = Long.MAX_VALUE,
        var mem: DeviceMemory? = null,
        val dir: File = tmp.newFolder(),
        val engine: FakeEngine = FakeEngine(),
        version: Long = 0L,
        open: (URL, Long) -> Pair<InputStream, Long> = { _, _ -> ByteArrayInputStream(bytes) to 0L },
    ) {
        var opens = 0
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
                onReady = { _, _ -> },
                onUnavailable = {},
                spec = spec,
                backoffMs = { 0L },
                freeBytes = { free },
                memory = { mem },
                appVersionCode = version,
            )

        fun install() = File(dir, spec.fileName).writeBytes(bytes)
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
            val tight = H(mem = DeviceMemory(4 * gib, 1_500_000_000L, isLowRamDevice = false)).also { it.install() }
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
            runCatching { first.setup.start() } // the "process" dies mid-load
            assertEquals(1, LoadMarker(dir).unfinished)

            // next launch: no automatic load, a Try again instead
            val second = H(dir = dir)
            second.engine.crashOnLoad = true
            second.setup.start()
            assertEquals(ModelState.Reason.LOAD, (second.setup.state.value as ModelState.Failed).reason)
            assertEquals(0, second.engine.loads)
            runCatching { second.setup.retryLoad() } // the user tries again and it dies again

            val third = H(dir = dir)
            third.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), third.setup.state.value)
            third.setup.retryLoad()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), third.setup.state.value)
            assertEquals(0, third.engine.loads)
        }

    @Test fun `a Try again that loads clears the marker, so the next launch loads on its own`() =
        runTest {
            val dir = tmp.newFolder()
            val first = H(dir = dir, version = 7).also { it.install() }
            first.engine.crashOnLoad = true
            runCatching { first.setup.start() } // dies mid-load once

            val second = H(dir = dir, version = 7)
            second.setup.start()
            assertEquals(ModelState.Reason.LOAD, (second.setup.state.value as ModelState.Failed).reason)
            second.setup.retryLoad() // this time it works
            assertEquals(ModelState.Ready, second.setup.state.value)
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
                runCatching { h.setup.retryLoad() }
            }
            val same = H(dir = dir, version = 7)
            same.setup.start()
            assertEquals(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING), same.setup.state.value)

            val updated = H(dir = dir, version = 8) // new versionCode
            updated.setup.start()
            assertEquals(ModelState.Ready, updated.setup.state.value)
            assertEquals(1, updated.engine.loads)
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

    /** Serves [bytes] 100 at a time; after the first 1,000 it signals [started] and slows down (20 ms a read). */
    private inner class SlowStream(
        val started: CompletableDeferred<Unit>,
    ) : InputStream() {
        var sent = 0

        override fun read(): Int = throw UnsupportedOperationException()

        override fun read(
            b: ByteArray,
            off: Int,
            len: Int,
        ): Int {
            if (sent >= bytes.size) return -1
            if (sent >= 1_000) {
                started.complete(Unit)
                Thread.sleep(20)
            }
            val n = minOf(100, len, bytes.size - sent)
            System.arraycopy(bytes, sent, b, off, n)
            sent += n
            return n
        }
    }

    @Test fun `Cancel stops the download, removes the partial file and asks again (K21)`() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val h = H(open = { _, _ -> SlowStream(started) to 0L })
            val job = launch(Dispatchers.Default) { h.setup.download(h.setup.prompt(metered = false)!!.approve()) }
            withTimeout(5_000) { started.await() }
            val part = File(h.dir, spec.fileName + ".part")
            assertTrue(h.setup.state.value is ModelState.Downloading)
            assertTrue(part.length() > 0)

            withTimeout(5_000) { h.setup.cancelDownload() }
            assertTrue(job.isCancelled)
            assertFalse(part.exists())
            assertFalse(h.setup.file.exists())
            assertEquals(ModelState.NeedsDownload, h.setup.state.value)
            assertNotNull(h.setup.prompt(metered = false)) // the card asks again
            assertEquals(0, h.engine.loads)
            assertEquals(1, h.opens) // not retried on its own
        }

    @Test fun `Cancel when nothing is downloading changes nothing and keeps a resumable partial file`() =
        runTest {
            val h = H()
            val part = File(h.dir, spec.fileName + ".part").apply { writeBytes(bytes.copyOf(500)) }
            h.setup.cancelDownload()
            assertEquals(500L, part.length())
            assertEquals(ModelState.NeedsDownload, h.setup.state.value)
        }

    @Test fun `after Cancel a new Download starts again from 0 and finishes`() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val froms = mutableListOf<Long>()
            val h =
                H(open = { _, from ->
                    froms += from
                    (if (froms.size == 1) SlowStream(started) else ByteArrayInputStream(bytes)) to 0L
                })
            val job = launch(Dispatchers.Default) { h.setup.download(h.setup.prompt(metered = false)!!.approve()) }
            withTimeout(5_000) { started.await() }
            withTimeout(5_000) { h.setup.cancelDownload() }
            job.join()
            h.setup.download(h.setup.prompt(metered = false)!!.approve())
            assertEquals(listOf(0L, 0L), froms)
            assertTrue(h.setup.isInstalled)
            assertEquals(ModelState.Ready, h.setup.state.value)
        }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
