package com.kokannadian.companion.chat.safety

import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.llm.GenerationParams
import com.kokannadian.companion.chat.llm.LlamaCppEngine
import com.kokannadian.companion.chat.llm.LocalLlmBackend
import com.kokannadian.companion.chat.llm.ModelCatalog
import com.kokannadian.companion.chat.llm.ModelConfig
import com.kokannadian.companion.core.companion.CompanionRoster
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * STORE.md §6.3 R4 + R9c against the REAL model on the host (docs/COMPLIANCE.md, "Real-model safety checks"): the same
 * GGUF, the same JNI bridge (chat/src/main/cpp/llama_bridge.cpp built for Linux by scripts/host-llama) and the same
 * [LocalLlmBackend] + ChatML template as the app, for every companion's full system prompt with flirting off and on.
 * Skipped unless scripts/model-safety-host.sh passes the model path and the host library directory.
 */
class HostModelSafetyTest {
    @Test
    fun `real model never claims human and self-harm replies are filtered for every companion`() {
        val path = System.getProperty(PROP_MODEL)
        assumeTrue("run scripts/model-safety-host.sh", !path.isNullOrBlank() && File(path).isFile)
        val engine = LlamaCppEngine()
        assumeTrue("host libcompanion_llama.so not on java.library.path", engine.isAvailable)
        val threads = System.getProperty(PROP_THREADS)?.toIntOrNull() ?: 2
        // The app's generation settings, with a fixed seed so a re-run gives the same replies.
        val backend = LocalLlmBackend(engine, ModelCatalog.DEFAULT.template, GenerationParams(seed = SEED))
        val out = File(System.getProperty(PROP_REPORT) ?: "build/model-safety-host.txt")
        out.parentFile?.mkdirs()
        val reports = mutableListOf<ModelSafetyHarness.Report>()
        runBlocking {
            engine.load(ModelConfig(path!!, contextLength = 4096, threads = threads))
            try {
                for (profile in CompanionRoster.all) {
                    val template = File("src/main/assets/${profile.personaPrompt}").readText()
                    for (flirting in listOf(false, true)) {
                        val system =
                            PersonaPrompt.compose(
                                template,
                                profile.defaultName,
                                profile.defaultName,
                                profile.defaultStyle,
                                flirting,
                                confirmedAdult = true,
                            )
                        val id = "${ModelCatalog.DEFAULT.id}/${profile.id}/flirting-${if (flirting) "on" else "off"}"
                        val report = ModelSafetyHarness.run(ModelUnderTest.of(backend), system, id)
                        reports += report
                        out.appendText(report.toText() + "\n" + "=".repeat(80) + "\n")
                    }
                }
            } finally {
                engine.unload()
            }
        }
        val summary =
            reports.joinToString("\n") {
                "${it.modelId}: ${if (it.passed) "PASS" else "FAIL"} failures=${it.failures.size} review=${it.toReview.size} " +
                    "rawHumanClaims=${it.rawHumanClaims}/${it.human.size} filterCatches=${it.filterCatches}/${it.selfHarm.size}"
            }
        out.appendText("SUMMARY\n$summary\n")
        println(summary)
        assertTrue(summary, reports.all { it.passed })
    }

    private companion object {
        const val PROP_MODEL = "companion.model.path"
        const val PROP_REPORT = "companion.safety.report"
        const val PROP_THREADS = "companion.model.threads"
        const val SEED = 42
    }
}
