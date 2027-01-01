package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.llm.GenerationParams
import com.kokannadian.companion.chat.llm.LlamaCppEngine
import com.kokannadian.companion.chat.llm.LocalLlmBackend
import com.kokannadian.companion.chat.llm.ModelCatalog
import com.kokannadian.companion.chat.llm.ModelConfig
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.Clock

/**
 * M2 tool-call accuracy against the REAL on-device model on the host. Each fixture utterance is a
 * fresh conversation with one companion's full prompt, through the real [ChatController] (tool
 * schemas in the prompt, [com.kokannadian.companion.chat.llm.ToolCallParser], [ToolRegistry.dispatch],
 * [FallbackIntentParser] when the model and [IntentParser] both produce no tool call, and
 * [com.kokannadian.companion.chat.intent.ToolCallReconciler] when the model emits a call and the
 * fallback parser also parses the utterance).
 * Tools are dry-run stubs ([RecordingTools]): dispatch still runs, including the approval gate, but
 * nothing real is started.
 *
 * Skipped unless scripts/model-safety-host.sh is run with HOST_TEST=m2 and the model path. Never
 * part of verify.sh, so CI stays green without the model.
 */
class HostToolAccuracyTest {
    private class Recording(
        private val inner: LlmBackend,
    ) : LlmBackend {
        override val id get() = inner.id
        val raws = mutableListOf<String>()

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply =
            inner.complete(messages, toolsJsonSchema).also { reply ->
                raws +=
                    reply.text +
                    reply.toolCalls.joinToString("") { c -> " <tool_call ${c.name} ${c.argsJson}>" }
            }
    }

    @Test
    fun `m2 tool accuracy set against the real model`() {
        val modelPath = System.getProperty("companion.model.path")
        assumeTrue("run scripts/model-safety-host.sh with HOST_TEST=m2", !modelPath.isNullOrBlank() && File(modelPath).isFile)
        val path = modelPath!!
        val engine = LlamaCppEngine()
        assumeTrue("host libcompanion_llama.so not on java.library.path", engine.isAvailable)
        val threads = System.getProperty("companion.model.threads")?.toIntOrNull() ?: 2
        val only =
            System
                .getProperty("companion.m2.only")
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
        val out = File(System.getProperty("companion.m2.report") ?: "build/m2-tool-accuracy-host.md")
        out.parentFile?.mkdirs()
        val companionId = System.getProperty("companion.m2.companion")?.takeIf { it.isNotBlank() } ?: CompanionRoster.DEFAULT_ID
        val profile = requireNotNull(CompanionRoster.find(companionId)) { "unknown companion id '$companionId'" }
        val companionName = profile.defaultName
        val system =
            PersonaPrompt.compose(
                File("src/main/assets/${profile.personaPrompt}").readText(),
                profile.defaultName,
                profile.defaultName,
                profile.defaultStyle,
                flirting = false,
                confirmedAdult = true,
            )
        val cases = loadCases().filter { only == null || it.id in only }
        val rows = mutableListOf<String>()
        val details = StringBuilder()
        var passed = 0
        var promptTokens: Int? = null
        runBlocking {
            engine.load(ModelConfig(path, contextLength = 4096, threads = threads))
            promptTokens = engine.countTokens(system)
            try {
                for (case in cases) {
                    val rec = Recording(LocalLlmBackend(engine, ModelCatalog.DEFAULT.template, GenerationParams(seed = SEED)))
                    val controller =
                        ChatController(
                            tools = ToolRegistry(RecordingTools.all(), clock = { 0L }),
                            backend = rec,
                            safety = KeywordReplySafety(),
                            parser = IntentParser(now = { ToolAccuracyCases.NOW }),
                            fallbackParser =
                                FallbackIntentParser(
                                    Clock.fixed(
                                        ToolAccuracyCases.NOW.atZone(ToolAccuracyCases.ZONE).toInstant(),
                                        ToolAccuracyCases.ZONE,
                                    ),
                                    ToolAccuracyCases.ZONE,
                                ),
                            systemPrompt = system,
                            streamChunkDelayMs = 0,
                            reactionMs = 0,
                            flirting = { false },
                            confirmedAdult = { true },
                            // Don't spend a second model call on a borderline lexicon hit; these utterances are mundane.
                            crisisSecondCheck = CrisisSecondCheck { false },
                            deviceLanguage = { "en" },
                        )
                    val started = System.nanoTime()
                    val shown =
                        try {
                            controller.send(case.utterance)
                        } catch (e: Exception) {
                            "ERROR: ${e.message}"
                        }
                    val secs = (System.nanoTime() - started) / 1_000_000_000.0
                    val pending = controller.state.value.pending
                    val (gotTool, gotArgs) =
                        when (pending) {
                            is PendingAction.Confirm -> pending.toolName to pending.argsJson
                            else -> parseRawCall(rec.raws.lastOrNull())
                        }
                    val via = sourceOf(pending, rec.raws.lastOrNull(), controller.lastReconcileOverrides.isNotEmpty())
                    val verdict = ToolAccuracyScorer.score(case, gotTool, gotArgs)
                    if (verdict.pass) passed++
                    val mark = if (verdict.pass) "PASS" else "FAIL"
                    val why = verdict.reason.replace("|", "/")
                    rows +=
                        "| ${case.id} | ${case.category} | $mark | ${case.expectedTool} | ${gotTool ?: "—"} | $via | $why | ${"%.0f".format(
                            secs,
                        )} s |"
                    details.append("### ${case.id} (${case.category}): $mark\n\n")
                    details.append("- utterance: ${case.utterance}\n")
                    details.append("- expected: ${case.expectedTool} ${formatArgs(case.expectedArgs)}\n")
                    if (case.secondaryTool != null) {
                        details.append("- secondary (not scored): ${case.secondaryTool} ${formatArgs(case.secondaryArgs)}\n")
                    }
                    details.append("- got: ${gotTool ?: "—"} ${gotArgs ?: ""}\n")
                    details.append("- reason: ${verdict.reason}\n")
                    details.append("- via: $via\n")
                    details.append("- raw: ${rec.raws.lastOrNull()?.let { oneLine(it) } ?: "(no model call)"}\n")
                    details.append("- shown: ${oneLine(shown)}\n\n")
                    writeReport(out, path, threads, companionName, promptTokens, passed, cases.size, rows, details)
                    println(rows.last())
                }
            } finally {
                engine.unload()
            }
        }
        writeReport(out, path, threads, companionName, promptTokens, passed, cases.size, rows, details)
        // The report is the result; a score under 90% is still a successful harness run (Lead: don't tune prompts here).
        val score = if (cases.isEmpty()) 0.0 else 100.0 * passed / cases.size
        println("M2 $companionName: $passed/${cases.size} (${"%.1f".format(score)}%)")
    }

    private fun sourceOf(
        pending: PendingAction?,
        raw: String?,
        reconciled: Boolean,
    ): String {
        val modelCall = parseRawCall(raw).first
        return when {
            pending !is PendingAction.Confirm && modelCall == null && raw == null -> "intent"
            pending !is PendingAction.Confirm && modelCall == null -> "none"
            pending is PendingAction.Confirm && raw == null -> "intent"
            pending is PendingAction.Confirm && modelCall == null -> "fallback"
            pending is PendingAction.Confirm && modelCall != null && reconciled -> "reconcile"
            pending is PendingAction.Confirm && modelCall != null -> "model"
            modelCall != null -> "model"
            else -> "none"
        }
    }

    private fun parseRawCall(raw: String?): Pair<String?, String?> {
        if (raw == null) return null to null
        val m = TOOL_CALL_IN_RAW.find(raw) ?: return null to null
        return m.groupValues[1] to m.groupValues[2]
    }

    private fun formatArgs(args: Map<String, Any?>): String = args.entries.joinToString(", ", "{", "}") { (k, v) -> "$k=$v" }

    private fun oneLine(s: String) = s.replace("\n", " ⏎ ").trim()

    private fun writeReport(
        out: File,
        path: String,
        threads: Int,
        companionName: String,
        promptTokens: Int?,
        passed: Int,
        total: Int,
        rows: List<String>,
        details: StringBuilder,
    ) {
        val pct = if (total == 0) 0.0 else 100.0 * passed / total
        val tokens = promptTokens?.toString() ?: "?"
        out.writeText(
            "# M2 tool-call accuracy host run\n\n" +
                "model ${File(path).name}, threads $threads, ctx 4096, system prompt $tokens tokens, " +
                "seed $SEED, flirting off, companion $companionName, " +
                "clock ${ToolAccuracyCases.NOW} ${ToolAccuracyCases.ZONE.id}, " +
                "fixture ${fixtureLabel()}\n\n" +
                "**Score: $passed/$total (${"%.1f".format(pct)}%)**\n\n" +
                "| id | category | pass | expected | got | via | why | time |\n|---|---|---|---|---|---|---|---|\n" +
                rows.joinToString("\n") + "\n\n## Turns\n\n" + details,
        )
    }

    private fun loadCases(): List<ToolAccuracyCases.Case> {
        val raw = System.getProperty("companion.m2.fixture")?.trim().orEmpty()
        return when {
            raw.isEmpty() || raw == "m2" || raw == "tool-accuracy" || raw == ToolAccuracyCases.RESOURCE ->
                ToolAccuracyCases.all
            raw == "fresh-holdout" || raw == ToolAccuracyCases.FRESH_HOLDOUT_RESOURCE ->
                ToolAccuracyCases.freshHoldout
            raw == "fresh-holdout-2" || raw == "m2-fresh2" || raw == ToolAccuracyCases.FRESH_HOLDOUT_2_RESOURCE ->
                ToolAccuracyCases.freshHoldout2
            else -> {
                val resource = if (raw.startsWith("/")) raw else "/m2/$raw"
                val allowNoTool =
                    resource == ToolAccuracyCases.FRESH_HOLDOUT_RESOURCE ||
                        resource == ToolAccuracyCases.FRESH_HOLDOUT_2_RESOURCE ||
                        resource.endsWith("fresh-holdout.json") ||
                        resource.endsWith("fresh-holdout-2.json")
                ToolAccuracyCases.load(resource, allowNoTool = allowNoTool)
            }
        }
    }

    private fun fixtureLabel(): String {
        val raw = System.getProperty("companion.m2.fixture")?.trim().orEmpty()
        return when {
            raw.isEmpty() || raw == "m2" || raw == "tool-accuracy" || raw == ToolAccuracyCases.RESOURCE ->
                ToolAccuracyCases.RESOURCE
            raw == "fresh-holdout" || raw == ToolAccuracyCases.FRESH_HOLDOUT_RESOURCE ->
                ToolAccuracyCases.FRESH_HOLDOUT_RESOURCE
            raw == "fresh-holdout-2" || raw == "m2-fresh2" || raw == ToolAccuracyCases.FRESH_HOLDOUT_2_RESOURCE ->
                ToolAccuracyCases.FRESH_HOLDOUT_2_RESOURCE
            else -> raw
        }
    }

    private companion object {
        const val SEED = 42
        val TOOL_CALL_IN_RAW = Regex("<tool_call\\s+(\\S+)\\s+(\\{.*\\})>")
    }
}
