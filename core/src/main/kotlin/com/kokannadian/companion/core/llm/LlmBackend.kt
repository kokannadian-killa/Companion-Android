package com.kokannadian.companion.core.llm

/** One message in a conversation sent to an [LlmBackend]. */
data class ChatMessage(
    val role: Role,
    val content: String,
    val toolName: String? = null,
) {
    enum class Role { SYSTEM, USER, ASSISTANT, TOOL }
}

/** A tool call parsed from model output. */
data class ToolCall(
    val name: String,
    val argsJson: String,
)

/** Model output: plain text and/or tool calls. */
data class LlmReply(
    val text: String,
    val toolCalls: List<ToolCall> = emptyList(),
)

/** Abstract on-device (or remote) model. Default plan: small quantized model via llama.cpp (1.5B-3B). */
interface LlmBackend {
    val id: String

    suspend fun complete(
        messages: List<ChatMessage>,
        toolsJsonSchema: String?,
    ): LlmReply
}
