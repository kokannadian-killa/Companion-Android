package com.kokannadian.companion.voice.piper

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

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

    @Test fun cancelStopsTheDownloadAndKeepsThePartial() =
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
            m2.cancel(v.id)
            job.join()
            val state = m2.states.value[v.id]
            assertTrue(state.toString(), state is PiperInstallState.NotInstalled && state.partialBytes > 0)
            assertNull(m.installedFiles(v.id))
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
}
