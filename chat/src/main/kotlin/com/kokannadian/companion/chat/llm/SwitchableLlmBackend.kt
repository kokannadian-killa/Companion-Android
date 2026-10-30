package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply

/**
 * The chat's backend: the on-device model once it is downloaded and loaded ([local]), else [fallback] (Echo). The
 * app swaps [local] in from [ModelSetup] and clears it on unload.
 *
 * [fallbackAllowed] is false in builds with the native bridge (`BuildConfig.CHAT_NATIVE`): then [fallback] is never
 * called and [complete] throws [ModelNotReadyException] until the model is loaded (ChatController turns that into
 * [ChatReadiness.NOT_READY_REPLY]; the app holds messages before they get here, see [ChatReadiness]). With
 * [fallbackAllowed] true (builds without native code) a missing model just keeps Echo.
 * The crisis check (R9a/b) runs in ChatController before any backend is called, so it stays ahead of the model.
 */
class SwitchableLlmBackend(
    private val fallback: LlmBackend,
    private val fallbackAllowed: Boolean = true,
) : LlmBackend {
    @Volatile private var current: Pair<String, LlmBackend>? = null

    /** The model id for reports (e.g. the ModelCatalog id) while the local model is active, else the fallback's id. */
    override val id: String get() = current?.first ?: if (fallbackAllowed) fallback.id else NOT_READY_ID

    val isLocal: Boolean get() = current != null

    fun useLocal(
        modelId: String,
        backend: LlmBackend,
    ) {
        current = modelId to backend
    }

    fun useFallback() {
        current = null
    }

    override suspend fun complete(
        messages: List<ChatMessage>,
        toolsJsonSchema: String?,
    ): LlmReply {
        current?.let { return it.second.complete(messages, toolsJsonSchema) }
        if (!fallbackAllowed) throw ModelNotReadyException()
        return fallback.complete(messages, toolsJsonSchema)
    }

    companion object {
        /** [id] while no model is loaded in a build that may not use Echo. */
        const val NOT_READY_ID = "model-not-ready"
    }
}
