package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.chat.EchoLlmBackend
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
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

/** First-run model download (approval, resume, retry, checksum refusal) and the Echo fallback. No network. */
class ModelSetupTest {
    @get:Rule val tmp = TemporaryFolder()

    private val bytes = ByteArray(10_000) { (it % 251).toByte() }
    private val spec =
        ModelCatalog.DEFAULT.copy(sizeBytes = bytes.size.toLong(), sha256 = sha(bytes), url = "https://example.invalid/m.gguf")

    private class FakeEngine(
        var failLoad: Boolean = false,
    ) : LlmEngine {
        var loadedPath: String? = null
        override val isLoaded get() = loadedPath != null

        override suspend fun load(config: ModelConfig) {
            if (failLoad) throw LlmException("bad file")
            loadedPath = config.path
        }

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> = flowOf("hi from the model")

        override fun cancel() = Unit

        override suspend fun unload() {
            loadedPath = null
        }
    }

    private inner class Harness(
        open: (URL, Long) -> Pair<InputStream, Long>,
        val engine: FakeEngine = FakeEngine(),
        available: Boolean = true,
    ) {
        val dir: File = tmp.newFolder()
        val backend = SwitchableLlmBackend(EchoLlmBackend())
        var localEngine: LlmEngine? = null
        val setup =
            ModelSetup(
                dir = dir,
                engine = engine,
                engineAvailable = { available },
                downloader = ModelDownloader(open),
                onReady = { e, s ->
                    localEngine = e
                    backend.useLocal(s.id, LocalLlmBackend(e, s.template))
                },
                onUnavailable = {
                    backend.useFallback()
                    localEngine = null
                },
                spec = spec,
                backoffMs = { 0L },
            )
    }

    @Test fun `nothing downloads until the user approves and the prompt carries size and metered`() =
        runTest {
            var calls = 0
            val h =
                Harness({ _, _ ->
                    calls++ to 0L
                    ByteArrayInputStream(bytes) to 0L
                })
            h.setup.start()
            assertEquals(ModelState.NeedsDownload, h.setup.state.value)
            assertEquals(0, calls)
            val p = h.setup.prompt(metered = true)!!
            assertTrue(p.metered)
            assertEquals(bytes.size.toLong(), p.spec.sizeBytes)
            assertEquals("echo", h.backend.id)
        }

    @Test fun `approved download is verified then loaded and the chat switches to the model`() =
        runTest {
            val h = Harness({ _, _ -> ByteArrayInputStream(bytes) to 0L })
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(ModelState.Ready, h.setup.state.value)
            assertTrue(h.setup.file.isFile)
            assertEquals(h.setup.file.path, h.engine.loadedPath)
            assertTrue(h.localEngine!!.isLoaded) // the loaded engine (behind the first-reply watch, ModelSetupGuardsTest)
            assertEquals(spec.id, h.backend.id)
            val reply = h.backend.complete(listOf(ChatMessage(ChatMessage.Role.USER, "hey")), null)
            assertEquals("hi from the model", reply.text)
        }

    @Test fun `an approval is single use`() =
        runTest {
            val h = Harness({ _, _ -> ByteArrayInputStream(bytes) to 0L })
            val approved = h.setup.prompt(false)!!.approve()
            h.setup.download(approved)
            val second = runCatching { h.setup.download(approved) }
            assertTrue(second.exceptionOrNull() is IllegalStateException)
        }

    @Test fun `a dropped connection resumes from the part file on the next attempt`() =
        runTest {
            val offsets = mutableListOf<Long>()
            val h =
                Harness({ _, from ->
                    offsets += from
                    if (offsets.size == 1) {
                        // first attempt: half the file, then the connection dies
                        object : InputStream() {
                            var i = 0

                            override fun read(): Int = if (i < 5_000) bytes[i++].toInt() and 0xff else throw IOException("reset")

                            override fun read(
                                b: ByteArray,
                                off: Int,
                                len: Int,
                            ): Int {
                                if (i >= 5_000) throw IOException("reset")
                                val n = minOf(len, 5_000 - i)
                                System.arraycopy(bytes, i, b, off, n)
                                i += n
                                return n
                            }
                        } to 0L
                    } else {
                        ByteArrayInputStream(bytes, from.toInt(), bytes.size - from.toInt()) to from
                    }
                })
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(listOf(0L, 5_000L), offsets)
            assertEquals(ModelState.Ready, h.setup.state.value)
        }

    @Test fun `gives up after three attempts and keeps Echo`() =
        runTest {
            var calls = 0
            val h =
                Harness({ _, _ ->
                    calls++
                    throw IOException("offline")
                })
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(3, calls)
            assertEquals(ModelState.Reason.DOWNLOAD, (h.setup.state.value as ModelState.Failed).reason)
            assertEquals("echo", h.backend.id)
            assertNull(h.localEngine)
        }

    @Test fun `a checksum mismatch deletes the file, is not retried and is never loaded`() =
        runTest {
            var calls = 0
            val tampered = bytes.copyOf().also { it[42] = 0 }
            val h =
                Harness({ _, _ ->
                    calls++
                    ByteArrayInputStream(tampered) to 0L
                })
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(1, calls)
            assertEquals(ModelState.Reason.CHECKSUM, (h.setup.state.value as ModelState.Failed).reason)
            assertFalse(h.setup.file.exists())
            assertFalse(File(h.dir, spec.fileName + ".part").exists())
            assertNull(h.engine.loadedPath)
            assertEquals("echo", h.backend.id)
        }

    @Test fun `a load failure falls back to Echo cleanly`() =
        runTest {
            val h = Harness({ _, _ -> ByteArrayInputStream(bytes) to 0L }, engine = FakeEngine(failLoad = true))
            h.setup.download(h.setup.prompt(false)!!.approve())
            assertEquals(ModelState.Reason.LOAD, (h.setup.state.value as ModelState.Failed).reason)
            assertNull(h.localEngine)
            val reply = h.backend.complete(listOf(ChatMessage(ChatMessage.Role.USER, "hey")), null)
            assertTrue(reply.text.startsWith("You said"))
        }

    @Test fun `an installed model loads on start without downloading, and builds without the bridge stay on Echo`() =
        runTest {
            val h = Harness({ _, _ -> error("must not download") })
            h.setup.file.writeBytes(bytes)
            h.setup.start()
            assertEquals(ModelState.Ready, h.setup.state.value)
            val none = Harness({ _, _ -> error("must not download") }, available = false)
            none.setup.start()
            assertEquals(ModelState.Unavailable, none.setup.state.value)
            assertNull(none.setup.prompt(false))
            assertEquals("echo", none.backend.id)
        }

    @Test fun `unload goes back to Echo`() =
        runTest {
            val h = Harness({ _, _ -> ByteArrayInputStream(bytes) to 0L })
            h.setup.download(h.setup.prompt(false)!!.approve())
            h.setup.unload()
            assertEquals("echo", h.backend.id)
            assertNull(h.localEngine)
        }

    @Test fun `the switchable backend uses the local model only while set`() =
        runTest {
            val local =
                object : LlmBackend {
                    override val id = "x"

                    override suspend fun complete(
                        messages: List<ChatMessage>,
                        toolsJsonSchema: String?,
                    ) = LlmReply("local")
                }
            val b = SwitchableLlmBackend(EchoLlmBackend())
            b.useLocal("model-id", local)
            assertEquals("model-id", b.id)
            assertEquals("local", b.complete(emptyList(), null).text)
            b.useFallback()
            assertEquals("echo", b.id)
        }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
