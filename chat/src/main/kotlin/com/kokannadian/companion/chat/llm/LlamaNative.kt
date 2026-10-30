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
