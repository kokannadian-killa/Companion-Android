package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * [LlmEngine] backed by llama.cpp through [NativeLlama] ([JniLlama] on the phone). CPU only, fully offline.
 *
 * The native handle is guarded by [handleLock] so it is never used after it is freed (a native crash):
 * - [generate] and [countTokens] read the handle and make their native call while holding the **read** lock, so any
 *   number of them may run, and the handle stays valid until they return. The read lock is taken and released on the
 *   same thread, around one blocking native call, with no suspension inside.
 * - [load] and [unload] change the handle under the **write** lock, which waits for those calls to finish. So unload
 *   doesn't wait out a whole reply, it first sets [closing] and the native cancel flag: the generation stops at its next
 *   prompt batch or token (the token callback also says stop while [closing], which covers a cancel cleared by
 *   nativeGenerate's own reset as it starts). New calls see [closing] and don't start.
 * - [load] frees an old handle itself (it never calls [unload]), and nothing here takes ModelSetup's lock, so with
 *   ModelSetup's lock always taken first there is one lock order and no deadlock.
 */
class LlamaCppEngine internal constructor(
    private val native: NativeLlama,
) : LlmEngine {
    constructor() : this(JniLlama)

    private val handleLock = ReentrantReadWriteLock()
    private val busy = AtomicBoolean(false)

    /** How many [unload] / [load] calls are replacing the handle; while any is, new native calls don't start. */
    private val replacing = AtomicInteger(0)

    private val closing: Boolean get() = replacing.get() > 0

    @Volatile private var handle = 0L

    /** The context length [handle] was loaded with; 0 while nothing is loaded. */
    @Volatile private var loadedContext = 0

    val isAvailable: Boolean get() = native.isAvailable
    override val isLoaded: Boolean get() = handle != 0L
    override val isBusy: Boolean get() = busy.get()

    override suspend fun load(config: ModelConfig) =
        withContext(Dispatchers.IO) {
            if (!isAvailable) throw LlmException("Native llama.cpp bridge not built (use -Pcompanion.chat.native=true)")
            if (!File(config.path).isFile) throw LlmException("Model file not found: ${config.path}")
            replaceHandle {
                val h = native.load(config.path, config.contextLength, config.threads, config.batchSize, config.useMmap)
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
            if (handle == 0L) throw LlmException("No model loaded")
            if (!busy.compareAndSet(false, true)) throw LlmException("Generation already running")
            val matcher = StopStringMatcher(params.stop)
            // Set when the caller stops collecting. The native cancel flag alone can be missed: nativeGenerate resets it
            // as it starts, and this channel only reports closed once the native call has returned.
            val stopped = AtomicBoolean(false)
            val job =
                launch(Dispatchers.Default) {
                    try {
                        val rc =
                            handleLock.read {
                                val h = handle
                                if (h == 0L || closing) {
                                    null
                                } else {
                                    native.generate(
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
                                        !matcher.stopped && !isClosedForSend && !closing && !stopped.get()
                                    }
                                }
                            }
                        if (rc == null) {
                            close(LlmException("No model loaded"))
                        } else {
                            matcher.flush().takeIf { it.isNotEmpty() }?.let { trySend(it) }
                            when (rc) {
                                -2 -> close(LlmException("Prompt too long for the context window"))
                                -1, -3 -> close(LlmException("llama.cpp decode failed ($rc)"))
                                else -> close()
                            }
                        }
                    } finally {
                        busy.set(false)
                    }
                }
            awaitClose {
                stopped.set(true)
                if (job.isActive) cancelRunning()
            }
        }.flowOn(Dispatchers.Default)

    override fun cancel() = cancelRunning()

    override suspend fun unload() =
        withContext(Dispatchers.IO) {
            replaceHandle { }
        }

    override val contextLength: Int? get() = loadedContext.takeIf { it > 0 && handle != 0L }

    override fun countTokens(text: String): Int? =
        handleLock.read {
            val h = handle
            if (h == 0L || closing) null else native.countTokens(h, text.toByteArray(Charsets.UTF_8)).takeIf { it >= 0 }
        }

    /**
     * Frees the current handle (if any), then runs [then] (load sets the new handle there), all under the write lock.
     * A running generation is asked to stop first, so the wait is one prompt batch or token, not a whole reply.
     */
    private fun replaceHandle(then: () -> Unit) {
        replacing.incrementAndGet()
        try {
            cancelRunning()
            handleLock.write {
                val h = handle
                if (h != 0L) {
                    handle = 0L
                    loadedContext = 0
                    native.unload(h)
                }
                then()
            }
        } finally {
            replacing.decrementAndGet()
        }
    }

    /**
     * Sets the native cancel flag of the generation in progress. Only while the handle is certainly alive: the read
     * lock is tried, not waited for (a writer holding it has already freed or is freeing the handle, and asked to stop).
     */
    private fun cancelRunning() {
        val lock = handleLock.readLock()
        if (!lock.tryLock()) return
        try {
            handle.takeIf { it != 0L }?.let(native::cancel)
        } finally {
            lock.unlock()
        }
    }
}
