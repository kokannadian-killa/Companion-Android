package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply

/**
 * The chat's backend: the on-device model once it is downloaded and loaded ([local]), else [fallback] (Echo). The
 * app swaps [local] in from [ModelSetup] and clears it on unload, so a missing model or a failed load just keeps Echo.
 * The crisis check (R9a/b) runs in ChatController before any backend is called, so it stays ahead of the model.
 */
class SwitchableLlmBackend(
    private val fallback: LlmBackend,
) : LlmBackend {
    @Volatile private var current: Pair<String, LlmBackend>? = null

    /** The model id for reports (e.g. the ModelCatalog id) while the local model is active, else the fallback's id. */
    override val id: String get() = current?.first ?: fallback.id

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
    ): LlmReply = (current?.second ?: fallback).complete(messages, toolsJsonSchema)
}
