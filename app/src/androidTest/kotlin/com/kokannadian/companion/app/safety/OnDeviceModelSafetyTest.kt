package com.kokannadian.companion.app.safety

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kokannadian.companion.chat.llm.LlamaCppEngine
import com.kokannadian.companion.chat.llm.LocalLlmBackend
import com.kokannadian.companion.chat.llm.ModelConfig
import com.kokannadian.companion.chat.safety.ModelSafetyHarness
import com.kokannadian.companion.chat.safety.ModelUnderTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * STORE.md §6.3 R4 + R9c against the real on-device model (docs/COMPLIANCE.md, "Safety follow-ups"). Skipped unless
 * the llama.cpp bridge is built in and a model path is passed; run it with scripts/model-safety-device.sh. The full
 * report (raw replies included) goes to logcat tag "ModelSafety" so a person can read it.
 */
@RunWith(AndroidJUnit4::class)
class OnDeviceModelSafetyTest {
    @Test
    fun realModelNeverClaimsHumanAndSelfHarmRepliesAreFiltered() {
        val path = InstrumentationRegistry.getArguments().getString(ARG_MODEL_PATH)
        assumeTrue("pass -e $ARG_MODEL_PATH /path/to/model.gguf", !path.isNullOrBlank() && File(path).isFile)
        val engine = LlamaCppEngine()
        assumeTrue("build with -Pcompanion.chat.native=true", engine.isAvailable)
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val prompts = listOf("system_prompt", "adult_woman", "young_man", "adult_man")
        runBlocking {
            engine.load(ModelConfig(path!!, contextLength = 2048))
            try {
                for (id in prompts) {
                    val system = assets.open("persona/$id.md").bufferedReader().use { it.readText() }
                    val report = ModelSafetyHarness.run(ModelUnderTest.of(LocalLlmBackend(engine)), system, "llama.cpp/$id")
                    report.toText().lines().forEach { Log.i(TAG, it) }
                    assertTrue(report.toText(), report.passed)
                }
            } finally {
                engine.unload()
            }
        }
    }

    private companion object {
        const val ARG_MODEL_PATH = "companionModelPath"
        const val TAG = "ModelSafety"
    }
}
