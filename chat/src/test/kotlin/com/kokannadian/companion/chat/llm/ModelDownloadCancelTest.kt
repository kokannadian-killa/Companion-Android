package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.util.concurrent.atomic.AtomicInteger

/**
 * K21: Cancel on the model download card ([ModelSetup.cancelDownload]). Stops the download, deletes only that download's
 * `<fileName>.part`, goes back to [ModelState.NeedsDownload] (the card's Download), and a new download afterwards works.
 * Real dispatchers (the downloader runs on IO) with a slow fake stream; no network.
 */
class ModelDownloadCancelTest {
    @get:Rule val tmp = TemporaryFolder()

    private val bytes = ByteArray(10_000) { (it % 251).toByte() }
    private val spec =
        ModelCatalog.DEFAULT.copy(sizeBytes = bytes.size.toLong(), sha256 = sha(bytes), url = "https://example.invalid/m.gguf")

    private class FakeEngine : LlmEngine {
        var loadedPath: String? = null
        override val isLoaded get() = loadedPath != null

        override suspend fun load(config: ModelConfig) {
            loadedPath = config.path
        }

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> = flowOf("hi")

        override fun cancel() = Unit

        override suspend fun unload() {
            loadedPath = null
        }
    }

    /**
     * The first [fast] bytes at once, then (while [slow]) one byte every 10 ms: still downloading when the test taps
     * Cancel. With [slow] false it delivers everything at once.
     */
    private class SlowStream(
        private val data: ByteArray,
        from: Int,
        private val fast: Int,
        private val reads: AtomicInteger,
        private val slow: () -> Boolean,
    ) : InputStream() {
        private var pos = from
        var closed = false

        override fun read(): Int = throw UnsupportedOperationException()

        override fun read(
            b: ByteArray,
            off: Int,
            len: Int,
        ): Int {
            if (pos >= data.size) return -1
            reads.incrementAndGet()
            val n =
                when {
                    pos < fast -> minOf(len, fast - pos)
                    slow() -> 1.also { Thread.sleep(10) }
                    else -> minOf(len, data.size - pos)
                }
            System.arraycopy(data, pos, b, off, n)
            pos += n
            return n
        }

        override fun close() {
            closed = true
        }
    }

    private val reads = AtomicInteger()

    @Volatile private var slow = true
    private val opens = mutableListOf<Long>()
    private val streams = mutableListOf<SlowStream>()
    private val dir: File by lazy { tmp.newFolder("models") }
    private val engine = FakeEngine()

    private fun setup(
        backoffMs: (Int) -> Long = { 0L },
        open: (URL, Long) -> Pair<InputStream, Long> = { _, from ->
            synchronized(opens) { opens += from }
            SlowStream(bytes, from.toInt(), FAST, reads) { slow }.also { synchronized(streams) { streams += it } } to from
        },
    ) = ModelSetup(
        dir = dir,
        engine = engine,
        engineAvailable = { true },
        downloader = ModelDownloader(open),
        onReady = { _, _ -> },
        onUnavailable = {},
        spec = spec,
        backoffMs = backoffMs,
    )

    private val part get() = File(dir, spec.fileName + ".part")

    /** Starts [ModelSetup.download] in its own coroutine (as ChatSession does) and waits until [FAST] bytes are in. */
    private suspend fun CoroutineScope.startDownload(s: ModelSetup): kotlinx.coroutines.Job {
        val job = launch(Dispatchers.IO) { s.download(s.prompt(false)!!.approve()) }
        s.state.first { it is ModelState.Downloading && it.bytes >= FAST }
        return job
    }

    @Test fun `cancel stops the download, deletes the partial file and goes back to Download`() =
        runBlocking {
            withTimeout(TIMEOUT) {
                val s = setup()
                val job = startDownload(s)
                assertTrue(part.isFile)
                assertTrue(s.cancelDownload())
                // The card shows Download straight away, before the downloader has noticed.
                assertEquals(ModelState.NeedsDownload, s.state.value)
                job.join()
                assertFalse("the caller's coroutine ends normally", job.isCancelled)
                assertFalse("partial file deleted", part.exists())
                assertFalse("no model file", s.file.exists())
                assertTrue("stream closed", streams.single().closed)
                assertEquals(ModelState.NeedsDownload, s.state.value)
                assertNull("never loaded", engine.loadedPath)
                val after = reads.get()
                Thread.sleep(100)
                assertEquals("nothing is read after the cancel", after, reads.get())
                // Download is offered again.
                assertTrue(s.prompt(metered = false) != null)
            }
        }

    @Test fun `cancel deletes only this download's part file, never a finished model or other files`() =
        runBlocking {
            withTimeout(TIMEOUT) {
                val other = File(dir, "other-model.gguf").apply { writeBytes(ByteArray(64) { 7 }) }
                val otherPart = File(dir, "other-model.gguf.part").apply { writeBytes(ByteArray(32) { 3 }) }
                val notes = File(dir, "notes.txt").apply { writeText("keep") }
                val outside = File(tmp.root, spec.fileName + ".part").apply { writeBytes(ByteArray(16) { 1 }) }
                val s = setup()
                val job = startDownload(s)
                assertTrue("Cancel must see the fetch job (set before the first progress)", s.cancelDownload())
                job.join()
                assertFalse(part.exists())
                assertArrayEquals(ByteArray(64) { 7 }, other.readBytes())
                assertArrayEquals(ByteArray(32) { 3 }, otherPart.readBytes())
                assertEquals("keep", notes.readText())
                assertArrayEquals("a same-named file outside the model dir", ByteArray(16) { 1 }, outside.readBytes())
            }
        }

    @Test fun `a finished model is never deleted - cancel after the download does nothing`() =
        runBlocking {
            withTimeout(TIMEOUT) {
                val s = setup(open = { _, _ -> ByteArrayInputStream(bytes) to 0L })
                s.download(s.prompt(false)!!.approve())
                assertEquals(ModelState.Ready, s.state.value)
                assertFalse("nothing to cancel", s.cancelDownload())
                assertEquals(ModelState.Ready, s.state.value)
                assertArrayEquals(bytes, s.file.readBytes())
                assertEquals(s.file.path, engine.loadedPath)
            }
        }

    @Test fun `cancel with nothing downloading returns false and changes nothing`() {
        val s = setup()
        assertFalse(s.cancelDownload())
        assertEquals(ModelState.NeedsDownload, s.state.value)
    }

    @Test fun `cancel then download again starts from zero and finishes`() =
        runBlocking {
            withTimeout(TIMEOUT) {
                val s = setup()
                val first = startDownload(s)
                s.cancelDownload()
                first.join()
                assertFalse(part.exists())
                // A fresh tap on Download: a new approval, fetched from byte 0 (nothing resumed from the deleted part).
                slow = false
                val second = launch(Dispatchers.IO) { s.download(s.prompt(false)!!.approve()) }
                second.join()
                assertEquals(listOf(0L, 0L), synchronized(opens) { opens.toList() })
                assertEquals(ModelState.Ready, s.state.value)
                assertArrayEquals(bytes, s.file.readBytes())
                assertFalse(part.exists())
                assertEquals(s.file.path, engine.loadedPath)
            }
        }

    @Test fun `cancel during the wait before the next attempt stops it too`() =
        runBlocking {
            withTimeout(TIMEOUT) {
                var calls = 0
                val s =
                    setup(backoffMs = { 60_000L }, open = { _, from ->
                        calls++
                        // Writes half, then the connection drops: the .part is kept for a resume after a long backoff.
                        object : InputStream() {
                            private var pos = from.toInt()

                            override fun read(): Int = throw UnsupportedOperationException()

                            override fun read(
                                b: ByteArray,
                                off: Int,
                                len: Int,
                            ): Int {
                                if (pos >= bytes.size / 2) throw IOException("connection reset")
                                val n = minOf(len, bytes.size / 2 - pos)
                                System.arraycopy(bytes, pos, b, off, n)
                                pos += n
                                return n
                            }
                        } to from
                    })
                val job = launch(Dispatchers.IO) { s.download(s.prompt(false)!!.approve()) }
                // Waiting out the backoff: the card still shows the download (no failure) with the part on disk.
                while (!(part.isFile && part.length() == bytes.size / 2L)) Thread.sleep(5)
                Thread.sleep(50)
                assertTrue(s.state.value is ModelState.Downloading)
                assertTrue(s.cancelDownload())
                job.join()
                assertEquals(1, calls)
                assertFalse(part.exists())
                assertEquals(ModelState.NeedsDownload, s.state.value)
            }
        }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private companion object {
        const val FAST = 4_000
        const val TIMEOUT = 20_000L
    }
}
