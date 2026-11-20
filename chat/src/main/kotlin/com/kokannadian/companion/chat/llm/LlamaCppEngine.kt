package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** [LlmEngine] backed by llama.cpp through [LlamaNative]. CPU only, fully offline. */
class LlamaCppEngine : LlmEngine {
    private val lock = Mutex()
    private val busy = AtomicBoolean(false)

    @Volatile private var handle = 0L

    /** The context length [handle] was loaded with; 0 while nothing is loaded. */
    @Volatile private var loadedContext = 0

    val isAvailable: Boolean get() = LlamaNative.isAvailable
    override val isLoaded: Boolean get() = handle != 0L
    override val isBusy: Boolean get() = busy.get()

    override suspend fun load(config: ModelConfig) =
        withContext(Dispatchers.IO) {
            if (!isAvailable) throw LlmException("Native llama.cpp bridge not built (use -Pcompanion.chat.native=true)")
            if (!File(config.path).isFile) throw LlmException("Model file not found: ${config.path}")
            lock.withLock {
                if (handle != 0L) {
                    LlamaNative.nativeUnload(handle)
                    handle = 0L
                    loadedContext = 0
                }
                val h = LlamaNative.nativeLoad(config.path, config.contextLength, config.threads, config.batchSize, config.useMmap)
                if (h == 0L) throw LlmException("llama.cpp failed to load ${config.path}")
                handle = h
                loadedContext = config.contextLength
            }
        }

    override fun generate(
        prompt: String,
        params: GenerationParams,
    ): Flow<String> =
        callbackFlow {
            val h = handle
            if (h == 0L) throw LlmException("No model loaded")
            if (!busy.compareAndSet(false, true)) throw LlmException("Generation already running")
            val matcher = StopStringMatcher(params.stop)
            val job =
                launch(Dispatchers.Default) {
                    try {
                        val rc =
                            LlamaNative.nativeGenerate(
                                h,
                                prompt.toByteArray(Charsets.UTF_8),
                                params.maxTokens,
                                params.temperature,
                                params.topP,
                                params.minP,
                                params.repeatPenalty,
                                params.seed,
                            ) { bytes ->
                                val out = matcher.push(String(bytes, Charsets.UTF_8))
                                if (out.isNotEmpty()) trySend(out)
                                !matcher.stopped && !isClosedForSend
                            }
                        matcher.flush().takeIf { it.isNotEmpty() }?.let { trySend(it) }
                        when (rc) {
                            -2 -> close(LlmException("Prompt too long for the context window"))
                            -1, -3 -> close(LlmException("llama.cpp decode failed ($rc)"))
                            else -> close()
                        }
                    } finally {
                        busy.set(false)
                    }
                }
            awaitClose { if (job.isActive) LlamaNative.nativeCancel(h) }
        }.flowOn(Dispatchers.Default)

    override fun cancel() {
        handle.takeIf { it != 0L }?.let(LlamaNative::nativeCancel)
    }

    override suspend fun unload() =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (handle != 0L) {
                    LlamaNative.nativeUnload(handle)
                    handle = 0L
                    loadedContext = 0
                }
            }
        }

    override val contextLength: Int? get() = loadedContext.takeIf { it > 0 && handle != 0L }

    override fun countTokens(text: String): Int? =
        handle.takeIf { it != 0L }?.let { LlamaNative.nativeCountTokens(it, text.toByteArray(Charsets.UTF_8)) }?.takeIf { it >= 0 }
}
