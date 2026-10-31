package com.kokannadian.companion.app.chat

import android.app.Application
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.voice.PiperEngineProvider
import com.kokannadian.companion.voice.RoutingTtsEngine
import com.kokannadian.companion.voice.TtsEngine
import com.kokannadian.companion.voice.TtsEngineChoice
import com.kokannadian.companion.voice.VoiceSettings
import com.kokannadian.companion.voice.android.AndroidTtsEngine
import com.kokannadian.companion.voice.android.PiperTtsEngine
import com.kokannadian.companion.voice.piper.PiperVoiceFiles
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File
import java.util.Collections
import java.util.Locale

/**
 * Runtime half of the "TTS audio is never stored" guard (docs/EU-AI-OUTPUT-MARKING-SPEC.md, D1): speaking a reply on
 * the real system-voice engine, and on the real Piper engine (which fails to load on the JVM and falls back, as on a
 * phone whose voice files are broken), leaves the app's internal and external storage exactly as it was, and never
 * calls TextToSpeech.synthesizeToFile. The static half is :voice's TtsNeverStoredTest.
 *
 * A plain Application, so nothing of the app's own startup writes files while the snapshots are taken.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34], application = Application::class)
class TtsNeverStoredRuntimeTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Every file under the app's data dir (files, cache, code_cache, no_backup, ...) and its external dirs. */
    private fun roots(): List<File> =
        listOfNotNull(app.dataDir, app.filesDir, app.cacheDir, app.externalCacheDir, app.getExternalFilesDir(null)) +
            app.externalMediaDirs.filterNotNull()

    private fun snapshot(): Map<String, Pair<Long, Long>> =
        roots()
            .flatMap { root -> root.walkTopDown().filter(File::isFile).toList() }
            .associate { it.canonicalPath to (it.length() to it.lastModified()) }

    private class Events : TtsEngine.Listener {
        val log: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun onStart(utteranceId: String) {
            log += "start:$utteranceId"
        }

        override fun onDone(utteranceId: String) {
            log += "done:$utteranceId"
        }

        override fun onError(utteranceId: String) {
            log += "error:$utteranceId"
        }

        override fun onStopped(utteranceId: String) {
            log += "stopped:$utteranceId"
        }
    }

    /** AndroidTtsEngine.create, with Robolectric's TextToSpeech reporting a successful init. */
    private fun systemEngine(): Pair<AndroidTtsEngine, ShadowTextToSpeech> {
        ShadowTextToSpeech.addLanguageAvailability(Locale.getDefault())
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        var engine: AndroidTtsEngine? = null
        runTest {
            val job = launch { engine = AndroidTtsEngine.create(app) }
            runCurrent()
            val tts: TextToSpeech = requireNotNull(ShadowTextToSpeech.getLastTextToSpeechInstance()) { "no TextToSpeech built" }
            shadowOf(tts).onInitListener.onInit(TextToSpeech.SUCCESS)
            runCurrent()
            job.join()
        }
        val created = requireNotNull(engine) { "AndroidTtsEngine.create returned null" }
        return created to shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
    }

    private fun idleMain() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun systemVoiceSpeaksAndLeavesNoFiles() {
        val (system, shadow) = systemEngine()
        val events = Events()
        val router = RoutingTtsEngine(system, PiperEngineProvider { null })
        router.setListener(events)
        idleMain()
        val before = snapshot()

        assertTrue(router.speak("Good morning! Ready for the day?", "u1"))
        idleMain()

        assertEquals(listOf("Good morning! Ready for the day?"), shadow.spokenTextList)
        assertNull("synthesizeToFile must never be called", shadow.lastSynthesizeToFile)
        assertNull(shadow.lastSynthesizeToFileText)
        assertEquals("no file created or changed by speaking", before, snapshot())
        router.shutdown()
    }

    @Test fun piperVoiceFallsBackToTheSystemVoiceAndLeavesNoFiles() {
        val (system, shadow) = systemEngine()
        val dir = File(app.noBackupFilesDir, "tts-never-stored-test")
        // Paths only: nothing is created there, and the snapshot would show it if the engine did.
        val piper = PiperTtsEngine(PiperVoiceFiles(File(dir, "model.onnx"), File(dir, "tokens.txt"), File(dir, "lexicon.txt")))
        val events = Events()
        val router = RoutingTtsEngine(system, PiperEngineProvider { piper })
        router.applyEngineSettings(VoiceSettings(engine = TtsEngineChoice.PIPER, piperVoiceId = "test-voice"))
        router.setListener(events)
        idleMain()
        val before = snapshot()

        assertTrue(router.speak("Let's take a short walk.", "p1"))
        // Piper loads on its own worker thread; on the JVM the native library is missing, so it reports an error
        // and the router re-speaks the same utterance on the system voice.
        val deadline = System.currentTimeMillis() + 10_000
        while (shadow.spokenTextList.isEmpty() && System.currentTimeMillis() < deadline) Thread.sleep(10)
        idleMain()

        assertEquals(listOf("Let's take a short walk."), shadow.spokenTextList)
        assertNull("synthesizeToFile must never be called", shadow.lastSynthesizeToFile)
        assertTrue("no error reached the listener: ${events.log}", events.log.none { it.startsWith("error:") })
        assertTrue("Piper created its voice dir", !dir.exists())
        assertEquals("no file created or changed by speaking", before, snapshot())
        router.shutdown()
    }
}
