package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.llm.ToolCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Adapts an [LlmEngine] (llama.cpp on device) to :core's [LlmBackend]: applies the chat template,
 * injects the tool list into the system prompt, generates, and parses `<tool_call>` blocks.
 *
 * Wall-clock limits (QA follow-up 4 to #126): the first text must arrive within [firstTokenTimeoutMs] (prompt decode on a
 * slow phone) and the reply must finish within [generationTimeoutMs] after that. When either runs out the native
 * generation is cancelled (llama_bridge.cpp checks the cancel flag between tokens and between prompt batches). What
 * came back so far is kept if it is usable (cut back to the last full sentence); otherwise [GenerationTimeoutException].
 * Time to first token is passed to [log] for TEST_APK step 10g; the app writes it to the app-private [LlmTimingLog]
 * file (numbers only, never logcat, nothing sent anywhere).
 */
class LocalLlmBackend(
    private val engine: LlmEngine,
    private val template: ChatTemplate = ModelCatalog.DEFAULT.template,
    private val params: GenerationParams = GenerationParams(),
    private val firstTokenTimeoutMs: Long = FIRST_TOKEN_TIMEOUT_MS,
    private val generationTimeoutMs: Long = GENERATION_TIMEOUT_MS,
    /** Monotonic millis for the timing log only (the limits use the coroutine clock, so tests run on virtual time). */
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    /** One line per generation, e.g. `generation ttft_ms=2140 total_ms=9050 chars=212 stopped=none`. Local only. */
    private val log: (String) -> Unit = {},
) : LlmBackend {
    override val id: String = "llama.cpp"

    override suspend fun complete(
        messages: List<ChatMessage>,
        toolsJsonSchema: String?,
    ): LlmReply {
        val full = withTools(messages, toolsJsonSchema)
        // Kept inside the context window (PromptFit); tokenizing is native work, so not on the caller's (main) thread.
        val fitted =
            engine.contextLength?.let { ctx ->
                withContext(Dispatchers.Default) { PromptFit.fit(full, template, ctx, params.maxTokens, engine::countTokens) }
            } ?: full
        val prompt = template.format(fitted)
        // A generation that was just cancelled (time limit, crisis preemption) may still be winding down natively.
        withTimeoutOrNull(BUSY_WAIT_MS) { while (engine.isBusy) delay(50) }
        val raw = StringBuilder()
        val start = clock()
        var firstAt = -1L
        var stopped = Stop.NONE
        coroutineScope {
            // Buffered so the native callback never blocks on us; cancelling the channel cancels the native generation.
            val deltas =
                engine
                    .generate(prompt, params.copy(stop = (params.stop + template.stopStrings).distinct()))
                    .buffer(Channel.UNLIMITED)
                    .produceIn(this)
            try {
                val first = withTimeoutOrNull(firstTokenTimeoutMs) { deltas.receiveCatching() }
                when {
                    first == null -> stopped = Stop.FIRST_TOKEN
                    first.isClosed -> first.exceptionOrNull()?.let { throw it }
                    else -> {
                        firstAt = clock()
                        raw.append(first.getOrThrow())
                        val finished = withTimeoutOrNull(generationTimeoutMs) { for (d in deltas) raw.append(d) }
                        if (finished == null) stopped = Stop.GENERATION
                    }
                }
            } finally {
                deltas.cancel()
                if (stopped != Stop.NONE) engine.cancel()
            }
        }
        val end = clock()
        log(
            "generation ttft_ms=${if (firstAt < 0) "none" else (firstAt - start).toString()} total_ms=${end - start} " +
                "chars=${raw.length} stopped=${stopped.label}",
        )
        val parsed = ToolCallParser.parse(raw.toString())
        if (stopped != Stop.NONE) {
            // Cut off: a complete tool call still counts; a half-written one, or text with no full sentence, doesn't.
            if (parsed.calls.isNotEmpty()) return LlmReply(usableText(parsed.visibleText).orEmpty(), parsed.calls)
            val text =
                usableText(parsed.visibleText)
                    ?: throw GenerationTimeoutException("Generation stopped after ${end - start} ms (${stopped.label})")
            return LlmReply(text)
        }
        // Unparseable blocks become placeholder calls so ChatController knows a tool was attempted.
        val invalid = List(parsed.invalidCalls) { ToolCall(ToolCallParser.INVALID_CALL, "{}") }
        return LlmReply(parsed.visibleText, parsed.calls + invalid)
    }

    private enum class Stop(
        val label: String,
    ) {
        NONE("none"),
        FIRST_TOKEN("first_token_timeout"),
        GENERATION("generation_timeout"),
    }

    companion object {
        /**
         * Longest wait for the first text, in ms: TEST_APK step 10g fails a first reply that takes over 60 s. Covers
         * decoding the persona + tool prompt on a slow phone (later turns reuse the KV cache, so only new text is decoded).
         */
        const val FIRST_TOKEN_TIMEOUT_MS = 60_000L

        /** Longest a reply may keep generating after its first text, in ms (maxTokens=320 normally ends it first). */
        const val GENERATION_TIMEOUT_MS = 45_000L

        /** Longest a new chat reply waits for a cancelled one to stop natively (one token or one prompt batch). */
        private const val BUSY_WAIT_MS = 10_000L

        /** Shortest cut-off text worth showing; below it the honest "took too long" line is shown instead. */
        private const val MIN_USABLE_CHARS = 12

        /** [text] cut back to its last complete sentence, or null if nothing usable is left. */
        internal fun usableText(text: String): String? {
            val t = text.trim()
            val end = t.indexOfLast { it == '.' || it == '!' || it == '?' || it == '…' }
            val cut = if (end >= 0) t.substring(0, end + 1).trim() else ""
            return cut.takeIf { it.length >= MIN_USABLE_CHARS }
        }

        fun withTools(
            messages: List<ChatMessage>,
            toolsJson: String?,
        ): List<ChatMessage> {
            if (toolsJson.isNullOrBlank()) return messages
            val block =
                buildString {
                    append("\n\n# Tools\n\nYou may call one or more functions to assist with the user query.\n\n")
                    append("You are provided with function signatures within <tools></tools> XML tags:\n<tools>\n")
                    append(toolsJson)
                    append(
                        "\n</tools>\n\nFor each function call, return a json object with function name and arguments within <tool_call></tool_call> XML tags:\n",
                    )
                    append("<tool_call>\n{\"name\": <function-name>, \"arguments\": <args-json-object>}\n</tool_call>")
                }
            val i = messages.indexOfFirst { it.role == ChatMessage.Role.SYSTEM }
            return if (i < 0) {
                listOf(ChatMessage(ChatMessage.Role.SYSTEM, block.trim())) + messages
            } else {
                messages.toMutableList().also { it[i] = it[i].copy(content = it[i].content + block) }
            }
        }
    }
}
