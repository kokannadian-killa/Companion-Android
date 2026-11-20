package com.kokannadian.companion.voice.piper

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VoiceDataDownloaderTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = FakeServer()
    private val content = ByteArray(1000) { (it % 251).toByte() }

    @Test fun downloadsAndVerifies() =
        runTest {
            val f = server.file("model.onnx", content)
            val progress = mutableListOf<Long>()
            val out = VoiceDataDownloader(server.open).download(f, tmp.root) { progress += it }
            assertArrayEquals(content, out.readBytes())
            assertFalse(File(tmp.root, "model.onnx.part").exists())
            assertEquals(1000L, progress.last())
        }

    @Test fun checksumMismatchDeletesTheDownload() =
        runTest {
            val f = server.file("model.onnx", content).copy(sha256 = "0".repeat(64)) // fake pinned hash
            try {
                VoiceDataDownloader(server.open).download(f, tmp.root)
                fail("expected a mismatch")
            } catch (e: VoiceDownloadException) {
                assertTrue(e.message!!.contains("Checksum mismatch"))
            }
            assertFalse(File(tmp.root, "model.onnx").exists())
            assertFalse(File(tmp.root, "model.onnx.part").exists())
        }

    @Test fun badDataIsInvalidButAShortBodyIsAnInterruptionThatKeepsThePart() =
        runTest {
            val bad = server.file("bad.onnx", content).copy(sha256 = "0".repeat(64))
            try {
                VoiceDataDownloader(server.open).download(bad, tmp.root)
                fail("expected a mismatch")
            } catch (e: VoiceDownloadException) {
                assertTrue("a mismatch is invalid data, never resumed", e is VoiceDataInvalidException)
            }
            val f = server.file("model.onnx", content)
            val cut: (String, Long) -> OpenedDownload = { url, from ->
                val o = server.open(url, from)
                OpenedDownload(java.io.ByteArrayInputStream(o.stream.readNBytes(400)), o.offset)
            }
            try {
                VoiceDataDownloader(cut).download(f, tmp.root)
                fail("expected an interruption")
            } catch (_: java.io.EOFException) {
                // a cut-off body: an interruption (EOFException is not VoiceDataInvalidException)
            }
            assertEquals("the 400 bytes that arrived are kept", 400L, File(tmp.root, "model.onnx.part").length())
            server.requests.clear()
            val out = VoiceDataDownloader(server.open).download(f, tmp.root)
            assertEquals(listOf(f.url to 400L), server.requests)
            assertArrayEquals(content, out.readBytes())
        }

    @Test fun resumesFromThePartialFile() =
        runTest {
            val f = server.file("model.onnx", content)
            File(tmp.root, "model.onnx.part").writeBytes(content.copyOfRange(0, 400))
            val out = VoiceDataDownloader(server.open).download(f, tmp.root)
            assertEquals(listOf(f.url to 400L), server.requests)
            assertArrayEquals(content, out.readBytes())
        }

    @Test fun restartsWhenTheServerIgnoresRange() =
        runTest {
            server.honourRange = false
            val f = server.file("model.onnx", content)
            File(tmp.root, "model.onnx.part").writeBytes(ByteArray(400) { 9 }) // junk that must be discarded
            val out = VoiceDataDownloader(server.open).download(f, tmp.root)
            assertArrayEquals(content, out.readBytes())
        }

    @Test fun oversizedBodyIsRejectedAndRemoved() =
        runTest {
            val f = server.file("model.onnx", content).copy(sizeBytes = 500)
            try {
                VoiceDataDownloader(server.open).download(f, tmp.root)
                fail()
            } catch (_: VoiceDownloadException) {
            }
            assertFalse(File(tmp.root, "model.onnx.part").exists())
        }

    @Test fun cancelKeepsThePartialForResume() =
        runTest {
            val f = server.file("model.onnx", content)
            server.chunkSize = 100
            val job =
                async {
                    VoiceDataDownloader(server.open).download(f, tmp.root) { if (it >= 300) this.cancel() }
                }
            try {
                job.await()
                fail()
            } catch (_: CancellationException) {
            }
            val part = File(tmp.root, "model.onnx.part")
            assertTrue(part.length() in 300..399)
            assertFalse(File(tmp.root, "model.onnx").exists())
        }

    @Test fun alreadyVerifiedFileIsNotDownloadedAgain() =
        runTest {
            val f = server.file("model.onnx", content)
            File(tmp.root, "model.onnx").writeBytes(content)
            VoiceDataDownloader(server.open).download(f, tmp.root)
            assertTrue(server.requests.isEmpty())
        }

    @Test(expected = IllegalArgumentException::class)
    fun refusesUnpinnedFiles() =
        runTest {
            VoiceDataDownloader(server.open).download(server.file("x", content).copy(sha256 = ""), tmp.root)
        }
}
