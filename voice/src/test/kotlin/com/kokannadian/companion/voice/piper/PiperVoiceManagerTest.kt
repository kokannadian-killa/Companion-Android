package com.kokannadian.companion.voice.piper

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Executor

class PiperVoiceManagerTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = FakeServer()

    private fun dictionaryServed() {
        server.files[PiperVoiceCatalog.DICTIONARY.url] = FAKE_CMUDICT.toByteArray()
    }

    private fun TestScope.manager(vararg voices: PiperVoice): PiperVoiceManager {
        dictionaryServed()
        return PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), voices.toList())
    }

    // The dictionary is pinned to the real cmudict hash; the fake server serves fake bytes for it, so swap in a
    // fake-hashed dictionary through a voice-only download where needed.
    private fun TestScope.managerWithInstalledLexicon(vararg voices: PiperVoice): PiperVoiceManager {
        val m = manager(*voices)
        File(tmp.root, "piper/shared").mkdirs()
        File(tmp.root, "piper/shared/${PiperVoiceManager.LEXICON_FILE}").writeText("hello || h ə l ˈ o ʊ\n")
        return m
    }

    @Test fun requestingADownloadFetchesNothing() =
        runTest {
            val v = fakeVoice(server)
            val m = manager(v)
            val request = m.requestDownload(v.id)!!
            assertTrue(server.requests.isEmpty())
            assertEquals(v.sizeBytes + PiperVoiceCatalog.DICTIONARY.sizeBytes, request.totalBytes)
            assertEquals(listOf(v.sourceUrl, PiperVoiceCatalog.DICTIONARY_SOURCE), request.sourceUrls)
            assertEquals(v.license, request.licenses.first())
            assertEquals(PiperInstallState.NotInstalled(), m.states.value[v.id])
        }

    @Test fun approvedDownloadInstallsAndApprovalIsSingleUse() =
        runTest {
            val v = fakeVoice(server)
            val m = managerWithInstalledLexicon(v)
            val request = m.requestDownload(v.id)!!
            assertEquals(v.files, request.files) // lexicon already there: dictionary not fetched
            val approval = request.approve()
            m.download(approval)!!.join()
            assertEquals(PiperInstallState.Installed, m.states.value[v.id])
            assertNotNull(m.installedFiles(v.id))
            assertEquals(2, server.requests.size)
            assertNull(m.download(approval)) // reuse refused
            assertNull(m.requestDownload(v.id)) // already installed
        }

    @Test fun approvalFromAnotherManagerIsRejected() =
        runTest {
            val v = fakeVoice(server)
            val other = manager(v).requestDownload(v.id)!!.approve()
            val m = PiperVoiceManager(File(tmp.root, "other"), backgroundScope, VoiceDataDownloader(server.open), listOf(v))
            assertNull(m.download(other))
            assertTrue(server.requests.isEmpty())
        }

    @Test fun firstVoiceBuildsTheLexiconFromTheDictionary() =
        runTest {
            val v = fakeVoice(server)
            val fakeDict = server.file("cmudict.dict", FAKE_CMUDICT.toByteArray(), PiperVoiceCatalog.DICTIONARY.url)
            val m = manager(v)
            val request = m.requestDownload(v.id)!!
            // Same flow, but with the fake dictionary's (fake) hash instead of the real pinned one.
            val patched = DownloadRequest(request.voice, request.voice.files + fakeDict, m)
            m.download(patched.approve())!!.join()
            assertEquals(PiperInstallState.Installed, m.states.value[v.id])
            val files = m.installedFiles(v.id)!!
            val lex = files.lexicon.readLines().filterNot { it.startsWith("#") }
            assertEquals(listOf("hello || h ə l ˈ o ʊ", "world || w ˈ ɜ ː l d"), lex)
            assertFalse(File(tmp.root, "piper/shared/cmudict.dict").exists()) // only the lexicon is kept
        }

    @Test fun checksumMismatchFailsAndLeavesNothingBehind() =
        runTest {
            val v =
                fakeVoice(server).let {
                    it.copy(
                        files =
                            it.files.map { f ->
                                if (f.name ==
                                    PiperVoice.MODEL_FILE
                                ) {
                                    f.copy(sha256 = "f".repeat(64))
                                } else {
                                    f
                                }
                            },
                    )
                }
            val m = managerWithInstalledLexicon(v)
            m.download(m.requestDownload(v.id)!!.approve())!!.join()
            assertTrue(m.states.value[v.id] is PiperInstallState.Failed)
            assertFalse(File(tmp.root, "piper/${v.id}/model.onnx").exists())
            assertFalse(File(tmp.root, "piper/${v.id}/model.onnx.part").exists())
            assertNull(m.installedFiles(v.id))
        }

    @Test fun cancelStopsTheDownloadAndDeletesThePartial() =
        runTest {
            val v = fakeVoice(server, model = ByteArray(5000) { 1 })
            val m = managerWithInstalledLexicon(v)
            server.chunkSize = 100
            val reached = CompletableDeferred<Unit>()
            val slow = server.open
            val gated =
                VoiceDataDownloader { url, from ->
                    val o = slow(url, from)
                    OpenedDownload(
                        object : java.io.InputStream() {
                            override fun read() = o.stream.read()

                            override fun read(
                                b: ByteArray,
                                off: Int,
                                len: Int,
                            ): Int {
                                if (!reached.isCompleted) reached.complete(Unit) else Thread.sleep(20)
                                return o.stream.read(b, off, len)
                            }
                        },
                        o.offset,
                    )
                }
            val m2 = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, gated, listOf(v))
            val job = m2.download(m2.requestDownload(v.id)!!.approve())!!
            reached.await()
            assertTrue("a partial is on disk while downloading", File(tmp.root, "piper/${v.id}/model.onnx.part").exists())
            assertEquals(job, m2.cancel(v.id))
            job.join()
            assertEquals(PiperInstallState.NotInstalled(), m2.states.value[v.id])
            assertFalse("user Cancel deletes the partial and temp files", File(tmp.root, "piper/${v.id}").exists())
            assertTrue("shared lexicon untouched", File(tmp.root, "piper/shared/${PiperVoiceManager.LEXICON_FILE}").exists())
            assertNull(m.installedFiles(v.id))
            assertNull(m2.requestClearPartial(v.id)) // nothing left to clear
        }

    /** Serves the model, then fails on the tokens file (a network error after part of the voice arrived). */
    private fun failingOnTokens(): VoiceDataDownloader =
        VoiceDataDownloader { url, from ->
            if (url.endsWith(PiperVoice.TOKENS_FILE)) throw VoiceDownloadException("Download failed: HTTP 503")
            server.open(url, from)
        }

    @Test fun failureKeepsThePartialAndOffersClearWithSize() =
        runTest {
            val v = fakeVoice(server, model = ByteArray(5000) { 1 })
            managerWithInstalledLexicon(v)
            val m = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, failingOnTokens(), listOf(v))
            m.download(m.requestDownload(v.id)!!.approve())!!.join()

            val state = m.states.value[v.id]
            assertTrue(state.toString(), state is PiperInstallState.Failed)
            assertEquals(5000L, (state as PiperInstallState.Failed).partialBytes)
            assertTrue("kept for resume", File(tmp.root, "piper/${v.id}/model.onnx").exists())

            val clear = m.requestClearPartial(v.id)!!
            assertEquals(5000L, clear.bytes)
            assertTrue("asking deletes nothing", File(tmp.root, "piper/${v.id}/model.onnx").exists())
            assertTrue(m.clearPartial(clear.confirm()))
            assertFalse(File(tmp.root, "piper/${v.id}").exists())
            assertEquals(PiperInstallState.NotInstalled(), m.states.value[v.id])
            assertTrue(File(tmp.root, "piper/shared/${PiperVoiceManager.LEXICON_FILE}").exists())
        }

    @Test fun failedDownloadResumesFromThePartial() =
        runTest {
            val v = fakeVoice(server, model = ByteArray(5000) { 1 })
            managerWithInstalledLexicon(v)
            val failing = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, failingOnTokens(), listOf(v))
            failing.download(failing.requestDownload(v.id)!!.approve())!!.join()
            server.requests.clear()
            val m = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), listOf(v))
            assertEquals(PiperInstallState.NotInstalled(5000L), m.states.value[v.id]) // shown after a restart too
            m.download(m.requestDownload(v.id)!!.approve())!!.join()
            assertEquals(PiperInstallState.Installed, m.states.value[v.id])
            assertEquals("model not fetched again", listOf(v.files[1].url), server.requests.map { it.first })
        }

    @Test fun clearPartialNeverTouchesInstalledOrOtherVoices() =
        runTest {
            val a = fakeVoice(server, "a", model = ByteArray(3000) { 2 })
            val b = fakeVoice(server, "b", model = ByteArray(4000) { 3 })
            val m = managerWithInstalledLexicon(a, b)
            m.download(m.requestDownload("a")!!.approve())!!.join()
            assertTrue(m.isInstalled("a"))
            assertNull("installed voice: nothing to clear", m.requestClearPartial("a"))

            // b: an unfinished download, plus a link that points at a's installed model.
            val bDir = File(tmp.root, "piper/b").apply { mkdirs() }
            File(bDir, "model.onnx.part").writeBytes(ByteArray(1234))
            val aModel = File(tmp.root, "piper/a/model.onnx")
            java.nio.file.Files
                .createSymbolicLink(File(bDir, "linked.onnx").toPath(), aModel.toPath())
            val nested = File(bDir, "nested").apply { mkdirs() }
            File(nested, "keep.txt").writeText("not ours to delete")
            val unrelated = File(tmp.root, "keep-me.txt").apply { writeText("user data") }

            val again = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), listOf(a, b))
            val clear = again.requestClearPartial("b")!!
            assertEquals("regular files only, links not followed", 1234L, clear.bytes)
            assertTrue(again.clearPartial(clear.confirm()))

            assertFalse(File(bDir, "model.onnx.part").exists())
            assertFalse(
                "the link itself is removed",
                java.nio.file.Files
                    .exists(File(bDir, "linked.onnx").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS),
            )
            assertTrue("its target, a's installed model, is kept", aModel.isFile)
            assertTrue(again.isInstalled("a"))
            assertTrue("no sub-folders deleted", File(nested, "keep.txt").exists())
            assertTrue(File(tmp.root, "piper/shared/${PiperVoiceManager.LEXICON_FILE}").exists())
            assertTrue(unrelated.exists())
        }

    @Test fun idsThatCouldEscapeTheVoiceFolderAreRefused() =
        runTest {
            val outside = File(tmp.root, "outside").apply { mkdirs() }
            val victim = File(outside, "victim.bin").apply { writeBytes(ByteArray(10)) }
            File(tmp.root, "piper/shared").mkdirs()
            val shared = File(tmp.root, "piper/shared/${PiperVoiceManager.LEXICON_FILE}").apply { writeText("x") }
            val evil = listOf("../outside", "shared", "a/../../outside", ".").map { fakeVoice(server, it) }
            val m = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), evil)
            evil.forEach { v -> assertNull(v.id, m.requestClearPartial(v.id)) }
            assertTrue(victim.exists())
            assertTrue(shared.exists())
        }

    @Test fun clearPartialFromAnotherManagerIsRefused() =
        runTest {
            val v = fakeVoice(server)
            managerWithInstalledLexicon(v)
            File(tmp.root, "piper/${v.id}").mkdirs()
            File(tmp.root, "piper/${v.id}/model.onnx.part").writeBytes(ByteArray(7))
            val m = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), listOf(v))
            val other = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), listOf(v))
            val foreign = other.requestClearPartial(v.id)!!.confirm()
            assertFalse(m.clearPartial(foreign))
            assertTrue(File(tmp.root, "piper/${v.id}/model.onnx.part").exists())
        }

    @Test fun removalNeedsConfirmationAndDeletesOnlyThatVoice() =
        runTest {
            val a = fakeVoice(server, "a")
            val b = fakeVoice(server, "b")
            val m = managerWithInstalledLexicon(a, b)
            m.download(m.requestDownload("a")!!.approve())!!.join()
            m.download(m.requestDownload("b")!!.approve())!!.join()
            val unrelated = File(tmp.root, "keep-me.txt").apply { writeText("user data") }

            val removal = m.requestRemoval("a")!!
            assertTrue(m.isInstalled("a")) // asking deletes nothing
            assertTrue(m.remove(removal.confirm()))

            assertFalse(File(tmp.root, "piper/a").exists())
            assertTrue(m.isInstalled("b"))
            assertTrue(File(tmp.root, "piper/shared/${PiperVoiceManager.LEXICON_FILE}").exists()) // b still needs it
            assertTrue(unrelated.exists())
            assertEquals(PiperInstallState.NotInstalled(), m.states.value["a"])

            m.remove(m.requestRemoval("b")!!.confirm())
            assertFalse(File(tmp.root, "piper/shared").exists()) // last voice gone: shared lexicon goes too
            assertTrue(unrelated.exists())
        }

    @Test fun installedStateSurvivesARestart() =
        runTest {
            val v = fakeVoice(server)
            val m = managerWithInstalledLexicon(v)
            m.download(m.requestDownload(v.id)!!.approve())!!.join()
            val again = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), listOf(v))
            assertEquals(PiperInstallState.Installed, again.states.value[v.id])
        }

    @Test fun anUnreadableInstallMarkerMeansNotInstalledNeverAThrow() =
        runTest {
            val v = fakeVoice(server)
            val m = managerWithInstalledLexicon(v)
            m.download(m.requestDownload(v.id)!!.approve())!!.join()
            val marker = File(tmp.root, "piper/${v.id}/.installed")
            assertTrue(marker.isFile)
            marker.setReadable(false, false)
            try {
                assumeFalse("the test user can still read the file (root?)", marker.canRead())
                // readText() throws an IOException: the voice degrades to not installed, so speech uses the system voice.
                assertNull(m.installedFiles(v.id))
                val again = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, VoiceDataDownloader(server.open), listOf(v))
                assertTrue(again.states.value[v.id] is PiperInstallState.NotInstalled)
            } finally {
                marker.setReadable(true, false)
            }
            assertNotNull("readable again: installed again", m.installedFiles(v.id))
        }

    // --- shared dictionary partial (shared/cmudict.dict.part) -------------------------------------------------------

    private val sharedPart get() = File(tmp.root, "piper/shared/cmudict.dict.part")
    private val sharedDict get() = File(tmp.root, "piper/shared/cmudict.dict")

    /** An unfinished dictionary download left by an earlier attempt. No lexicon yet, so every download needs it. */
    private fun sharedPartialOnDisk() {
        File(tmp.root, "piper/shared").mkdirs()
        sharedPart.writeBytes(ByteArray(321) { 7 })
    }

    /** Serves slowly; completes `reached[id]` when voice `id` starts receiving bytes. */
    private fun slowDownloader(reached: Map<String, CompletableDeferred<Unit>>): VoiceDataDownloader =
        VoiceDataDownloader { url, from ->
            val o = server.open(url, from)
            val gate = reached.entries.firstOrNull { url.contains("/${it.key}/") }?.value
            OpenedDownload(
                object : java.io.InputStream() {
                    override fun read() = o.stream.read()

                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int {
                        if (gate != null && !gate.isCompleted) gate.complete(Unit) else Thread.sleep(20)
                        return o.stream.read(b, off, len.coerceAtMost(100))
                    }
                },
                o.offset,
            )
        }

    @Test fun cancelDeletesTheSharedPartialWhenNoOtherDownloadNeedsIt() =
        runTest {
            dictionaryServed()
            sharedPartialOnDisk()
            val a = fakeVoice(server, "a", model = ByteArray(50_000) { 1 })
            val reached = mapOf("a" to CompletableDeferred<Unit>())
            val m = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, slowDownloader(reached), listOf(a))
            val request = m.requestDownload("a")!!
            assertTrue("needs the dictionary", PiperVoiceCatalog.DICTIONARY in request.files)
            val job = m.download(request.approve())!!
            reached.getValue("a").await()
            m.cancel("a")
            job.join()
            assertFalse("idle: the shared partial goes too", sharedPart.exists())
            assertFalse(File(tmp.root, "piper/a").exists())
        }

    @Test fun sharedPartialIsKeptWhileAnotherDownloadIsActive() =
        runTest {
            dictionaryServed()
            sharedPartialOnDisk()
            val a = fakeVoice(server, "a", model = ByteArray(50_000) { 1 })
            val b = fakeVoice(server, "b", model = ByteArray(50_000) { 2 })
            val reached = mapOf("a" to CompletableDeferred<Unit>(), "b" to CompletableDeferred())
            val m = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, slowDownloader(reached), listOf(a, b))
            val jobA = m.download(m.requestDownload("a")!!.approve())!!
            val jobB = m.download(m.requestDownload("b")!!.approve())!!
            reached.getValue("a").await()
            reached.getValue("b").await()

            m.cancel("a")
            jobA.join()
            assertTrue("b is downloading and still needs it", sharedPart.exists())
            assertFalse("a's own partial is gone", File(tmp.root, "piper/a").exists())

            m.cancel("b")
            jobB.join()
            assertFalse("last download cancelled: now it goes", sharedPart.exists())
        }

    /** Runs queued coroutine steps only when the test says so, on the test thread: no real clock, no thread pool. */
    private class ManualExecutor : Executor {
        val queue = ArrayDeque<Runnable>()

        override fun execute(command: Runnable) {
            queue.addLast(command)
        }

        fun runNext() = requireNotNull(queue.removeFirstOrNull()) { "a step was due" }.run()
    }

    /**
     * Deterministic (docs/qa/FLAKY.md): the manager's and the downloader's IO work run on the same manual dispatcher as
     * the scope, so nothing waits on the real Dispatchers.IO or a wall clock. During a's first read the user cancels a
     * and starts b, which is launched but still queued when a's Cancel cleanup runs.
     */
    @Test fun sharedPartialIsKeptWhileAnotherDownloadIsQueued() {
        dictionaryServed()
        sharedPartialOnDisk()
        val a = fakeVoice(server, "a", model = ByteArray(50_000) { 1 })
        val b = fakeVoice(server, "b", model = ByteArray(50_000) { 2 })
        val exec = ManualExecutor()
        val dispatcher = exec.asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        var bStarted = false
        var onFirstReadOfA: (() -> Unit)? = null
        val downloader =
            VoiceDataDownloader(
                open = { url, from ->
                    val o = server.open(url, from)
                    if (url.contains("/b/")) bStarted = true
                    OpenedDownload(
                        object : java.io.InputStream() {
                            override fun read() = o.stream.read()

                            override fun read(
                                buf: ByteArray,
                                off: Int,
                                len: Int,
                            ): Int {
                                if (url.contains("/a/")) onFirstReadOfA?.also { onFirstReadOfA = null }?.invoke()
                                return o.stream.read(buf, off, len.coerceAtMost(100))
                            }
                        },
                        o.offset,
                    )
                },
                io = dispatcher,
            )
        try {
            val m = PiperVoiceManager(File(tmp.root, "piper"), scope, downloader, listOf(a, b), io = dispatcher)
            var jobB: Job? = null
            onFirstReadOfA = {
                m.cancel("a") // the user's Cancel while a is transferring
                jobB = m.download(m.requestDownload("b")!!.approve()) // queued behind it: launched, not started
            }
            val jobA = m.download(m.requestDownload("a")!!.approve())!!
            assertEquals(1, exec.queue.size)
            exec.runNext() // a starts, reads once (cancel + queue b), stops and runs its Cancel cleanup
            assertFalse("b hasn't started", bStarted)
            assertTrue(requireNotNull(jobB).isActive)
            assertTrue("b is queued and needs it", sharedPart.exists())
            assertFalse(File(tmp.root, "piper/a").exists())
            assertTrue(jobA.isCancelled)
        } finally {
            scope.cancel()
        }
    }

    @Test fun completedDictionaryIsNeverDeleted() =
        runTest {
            dictionaryServed()
            File(tmp.root, "piper/shared").mkdirs()
            sharedDict.writeText("hello HH AH0 L OW1\n") // finished download, lexicon not built yet
            val a = fakeVoice(server, "a", model = ByteArray(50_000) { 1 })
            val b = fakeVoice(server, "b")
            val reached = mapOf("a" to CompletableDeferred<Unit>())
            val m = PiperVoiceManager(File(tmp.root, "piper"), backgroundScope, slowDownloader(reached), listOf(a, b))
            val job = m.download(m.requestDownload("a")!!.approve())!!
            reached.getValue("a").await()
            m.cancel("a")
            job.join()
            assertTrue("Cancel keeps the finished dictionary", sharedDict.exists())

            // Remove with another voice still on disk: only the partial would go, never the dictionary.
            File(tmp.root, "piper/a").mkdirs()
            File(tmp.root, "piper/a/model.onnx").writeBytes(ByteArray(3))
            File(tmp.root, "piper/b").mkdirs()
            sharedPart.writeBytes(ByteArray(5))
            assertTrue(m.remove(m.requestRemoval("a")!!.confirm()))
            assertTrue("Remove keeps the finished dictionary", sharedDict.exists())
            assertFalse("Remove deletes the shared partial when nothing needs it", sharedPart.exists())
        }
}
