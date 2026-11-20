package com.kokannadian.companion.chat.llm

/**
 * JNI surface of src/main/cpp/llama_bridge.cpp (built only with -Pcompanion.chat.native=true).
 * Text crosses JNI as UTF-8 byte arrays so emoji survive modified-UTF-8.
 */
internal object LlamaNative {
    /** True once libcompanion_llama.so loaded; false on JVM tests or APKs built without native. */
    val isAvailable: Boolean by lazy {
        try {
            System.loadLibrary("companion_llama")
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun interface TokenCallback {
        /** Receives a complete UTF-8 chunk; return false to stop generating. */
        fun onToken(bytes: ByteArray): Boolean
    }

    external fun nativeLoad(
        path: String,
        nCtx: Int,
        nThreads: Int,
        nBatch: Int,
        useMmap: Boolean,
    ): Long

    external fun nativeCountTokens(
        handle: Long,
        text: ByteArray,
    ): Int

    external fun nativeCancel(handle: Long)

    external fun nativeGenerate(
        handle: Long,
        prompt: ByteArray,
        maxTokens: Int,
        temperature: Float,
        topP: Float,
        minP: Float,
        repeatPenalty: Float,
        seed: Int,
        callback: TokenCallback,
    ): Int

    external fun nativeUnload(handle: Long)
}

/** The calls [LlamaCppEngine] makes into native code: [JniLlama] on the phone, a fake in JVM tests. */
internal interface NativeLlama {
    val isAvailable: Boolean

    fun load(
        path: String,
        nCtx: Int,
        nThreads: Int,
        nBatch: Int,
        useMmap: Boolean,
    ): Long

    fun countTokens(
        handle: Long,
        text: ByteArray,
    ): Int

    /** Asks a running [generate] on [handle] to stop at its next prompt batch or token (an atomic flag, thread-safe). */
    fun cancel(handle: Long)

    fun generate(
        handle: Long,
        prompt: ByteArray,
        maxTokens: Int,
        temperature: Float,
        topP: Float,
        minP: Float,
        repeatPenalty: Float,
        seed: Int,
        callback: LlamaNative.TokenCallback,
    ): Int

    /** Frees [handle]; nothing may use it afterwards. */
    fun unload(handle: Long)
}

/** [NativeLlama] through JNI ([LlamaNative]). */
internal object JniLlama : NativeLlama {
    override val isAvailable: Boolean get() = LlamaNative.isAvailable

    override fun load(
        path: String,
        nCtx: Int,
        nThreads: Int,
        nBatch: Int,
        useMmap: Boolean,
    ) = LlamaNative.nativeLoad(path, nCtx, nThreads, nBatch, useMmap)

    override fun countTokens(
        handle: Long,
        text: ByteArray,
    ) = LlamaNative.nativeCountTokens(handle, text)

    override fun cancel(handle: Long) = LlamaNative.nativeCancel(handle)

    override fun generate(
        handle: Long,
        prompt: ByteArray,
        maxTokens: Int,
        temperature: Float,
        topP: Float,
        minP: Float,
        repeatPenalty: Float,
        seed: Int,
        callback: LlamaNative.TokenCallback,
    ) = LlamaNative.nativeGenerate(handle, prompt, maxTokens, temperature, topP, minP, repeatPenalty, seed, callback)

    override fun unload(handle: Long) = LlamaNative.nativeUnload(handle)
}
