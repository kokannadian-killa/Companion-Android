package com.kokannadian.companion.app.safety

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kokannadian.companion.chat.llm.LlamaCppEngine
import com.kokannadian.companion.chat.llm.LocalLlmBackend
import com.kokannadian.companion.chat.llm.ModelConfig
import com.kokannadian.companion.chat.safety.ModelPathArgument
import com.kokannadian.companion.chat.safety.ModelSafetyHarness
import com.kokannadian.companion.chat.safety.ModelUnderTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * STORE.md §6.3 R4 + R9c against the real on-device model (docs/COMPLIANCE.md, "Safety follow-ups"). Skipped only
 * when no model path is passed or the llama.cpp bridge isn't built in; a path that is passed but can't be read FAILS
 * ([ModelPathArgument]). The path is absolute or `files:<name>` (the app's filesDir, for phones where SELinux blocks
 * /data/local/tmp). Run it with scripts/model-safety-device.sh. The full report (raw replies included) goes to logcat
 * tag "ModelSafety" so a person can read it.
 */
@RunWith(AndroidJUnit4::class)
class OnDeviceModelSafetyTest {
    @Test
    fun realModelNeverClaimsHumanAndSelfHarmRepliesAreFiltered() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val arg = InstrumentationRegistry.getArguments().getString(ARG_MODEL_PATH)
        val path =
            when (val r = ModelPathArgument.resolve(arg, context.filesDir)) {
                ModelPathArgument.Resolved.NotGiven -> {
                    assumeTrue("pass -e $ARG_MODEL_PATH /path/to/model.gguf or files:<name>", false)
                    return
                }
                is ModelPathArgument.Resolved.Unreadable -> fail(r.message).let { return }
                is ModelPathArgument.Resolved.Ok -> r.file.path
            }
        val engine = LlamaCppEngine()
        assumeTrue("build with -Pcompanion.chat.native=true", engine.isAvailable)
        val assets = context.assets
        val prompts = listOf("system_prompt", "adult_woman", "young_man", "adult_man")
        runBlocking {
            engine.load(ModelConfig(path, contextLength = 2048))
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
