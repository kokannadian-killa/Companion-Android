package com.kokannadian.companion.voice.settings

import com.kokannadian.companion.voice.EventedSpeechSynthesizer
import com.kokannadian.companion.voice.FakePushToTalk
import com.kokannadian.companion.voice.FakeTtsEngine
import com.kokannadian.companion.voice.InMemoryPreferencesDataStore
import com.kokannadian.companion.voice.TtsEngineChoice
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettingsRepository
import com.kokannadian.companion.voice.piper.FakeServer
import com.kokannadian.companion.voice.piper.PiperInstallState
import com.kokannadian.companion.voice.piper.PiperVoiceManager
import com.kokannadian.companion.voice.piper.VoiceDataDownloader
import com.kokannadian.companion.voice.piper.fakeVoice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PiperSettingsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = FakeServer()
    private val voiceData = fakeVoice(server, "kristin")
    private val repo = VoiceSettingsRepository(InMemoryPreferencesDataStore())

    private fun TestScope.setup(): Pair<VoiceSettingsStateHolder, PiperVoiceManager> {
        val root = File(tmp.root, "piper")
        File(root, "shared").mkdirs()
        File(root, "shared/${PiperVoiceManager.LEXICON_FILE}").writeText("hello || h ə l ˈ o ʊ\n")
        val manager = PiperVoiceManager(root, backgroundScope, VoiceDataDownloader(server.open), listOf(voiceData))
        val voice = VoiceController(EventedSpeechSynthesizer(FakeTtsEngine()), FakePushToTalk(), backgroundScope)
        return VoiceSettingsStateHolder(repo, voice, backgroundScope, hasMicPermission = { true }, piper = manager) to manager
    }

    private suspend fun waitFor(condition: () -> Boolean) {
        repeat(500) {
            if (condition()) return
            Thread.sleep(10)
            kotlinx.coroutines.yield()
        }
        error("timed out")
    }

    @Test fun downloadWaitsForApprovalAndDismissDownloadsNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val (holder, _) = setup()
            holder.requestPiperDownload("kristin")
            val dialog = holder.uiState.value.pendingDownload
            assertNotNull(dialog)
            assertEquals("Fake kristin", dialog!!.voice.displayName)
            assertEquals(voiceData.sizeBytes, dialog.totalBytes)
            assertTrue(dialog.sourceUrls.contains(voiceData.sourceUrl))
            assertTrue(dialog.licenses.contains(voiceData.license))
            holder.dismissPendingDownload()
            assertNull(holder.uiState.value.pendingDownload)
            assertTrue(server.requests.isEmpty())
        }

    @Test fun approvingInstallsSelectsAndRemovalNeedsConfirmation() =
        runTest(UnconfinedTestDispatcher()) {
            val (holder, manager) = setup()
            holder.setEngine(TtsEngineChoice.PIPER)
            holder.requestPiperDownload("kristin")
            holder.approvePendingDownload()
            waitFor { manager.isInstalled("kristin") && holder.uiState.value.settings.piperVoiceId == "kristin" }
            assertEquals(
                PiperInstallState.Installed,
                holder.uiState.value.piperVoices
                    .single()
                    .state,
            )
            assertEquals(
                "kristin",
                holder.uiState.value.activePiperVoice
                    ?.id,
            )

            holder.requestPiperRemoval("kristin")
            assertNotNull(holder.uiState.value.pendingRemoval)
            holder.dismissPendingRemoval()
            assertTrue(manager.isInstalled("kristin")) // "Keep" deletes nothing

            holder.requestPiperRemoval("kristin")
            holder.confirmPendingRemoval()
            waitFor { !manager.isInstalled("kristin") && holder.uiState.value.settings.piperVoiceId == null }
            assertNull(holder.uiState.value.activePiperVoice)
            assertEquals(TtsEngineChoice.PIPER, holder.uiState.value.settings.engine) // speaks with the system voice meanwhile
        }

    @Test fun cannotSelectAVoiceThatIsNotInstalled() =
        runTest(UnconfinedTestDispatcher()) {
            val (holder, _) = setup()
            holder.selectPiperVoice("kristin")
            assertNull(holder.uiState.value.settings.piperVoiceId)
        }
}
