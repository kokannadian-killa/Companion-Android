package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.flow.Flow

/**
 * On-device text generation. Implementations MUST NOT perform network I/O.
 * One generation at a time; calling [generate] while another is running is an error.
 */
interface LlmEngine {
    val isLoaded: Boolean

    /**
     * A generation is running right now (prompt decode included). The crisis second check reads it so it never queues
     * behind a chat reply: busy means "show the card" at once (LlmYesNoCrisisCheck.onDevice).
     */
    val isBusy: Boolean get() = false

    /** Load model weights (mmap'd where possible). Safe to call again with a different model. */
    suspend fun load(config: ModelConfig)

    /**
     * Stream generated text for a fully templated [prompt]. Emits decoded text deltas.
     * Collection completes at end-of-generation, a stop string, or [cancel].
     * Stop strings are never emitted.
     */
    fun generate(
        prompt: String,
        params: GenerationParams = GenerationParams(),
    ): Flow<String>

    /** Stop the current generation as soon as possible (thread-safe, non-blocking). */
    fun cancel()

    /** Release native memory. */
    suspend fun unload()

    /** Exact token count if the engine can tokenize, else null (callers fall back to a heuristic). */
    fun countTokens(text: String): Int? = null

    /** Context window of the loaded model in tokens, or null when unknown or nothing is loaded ([PromptFit] then does nothing). */
    val contextLength: Int? get() = null
}

data class ModelConfig(
    val path: String,
    /** Context length in tokens. Keep small on phones: KV cache grows linearly with it. */
    val contextLength: Int = 4096,
    val threads: Int = defaultThreads(),
    val batchSize: Int = 256,
    val useMmap: Boolean = true,
) {
    companion object {
        /** Big cores only, roughly: half the cores, clamped to [2, 4]. */
        fun defaultThreads(): Int = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
    }
}

data class GenerationParams(
    val maxTokens: Int = 320,
    val temperature: Float = 0.7f,
    val topP: Float = 0.9f,
    val minP: Float = 0.05f,
    val repeatPenalty: Float = 1.1f,
    /** Negative = random seed. */
    val seed: Int = -1,
    val stop: List<String> = emptyList(),
)

open class LlmException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/** The downloaded model's SHA-256 (or size) is not the pinned one: the file was deleted and must never be loaded. */
class ModelChecksumException(
    message: String,
) : LlmException(message)

/**
 * The wall-clock limit ([LocalLlmBackend.FIRST_TOKEN_TIMEOUT_MS] / [LocalLlmBackend.GENERATION_TIMEOUT_MS]) stopped a
 * generation before anything usable came back. ChatController answers with a short honest "that took too long" line.
 */
class GenerationTimeoutException(
    message: String,
) : LlmException(message)
