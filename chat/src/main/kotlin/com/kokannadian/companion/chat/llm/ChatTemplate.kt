package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.ChatMessage.Role

/**
 * Prompt formatting for the instruct models in [ModelCatalog]. Done in Kotlin (not via
 * llama_chat_apply_template) so it is unit-testable and handles tool turns uniformly.
 *
 * Tool results are wrapped in `<tool_response>` (Qwen2.5's native format); for other
 * families the system prompt explains the same convention.
 */
enum class ChatTemplate(
    val stopStrings: List<String>,
) {
    /** Qwen2.5 Instruct (ChatML). */
    CHATML(listOf("<|im_end|>", "<|endoftext|>", "<|im_start|>", "<tool_response>")) {
        override fun format(
            messages: List<ChatMessage>,
            addGenerationPrompt: Boolean,
        ) = buildString {
            for (m in messages) {
                when (m.role) {
                    Role.SYSTEM -> append("<|im_start|>system\n").append(m.content).append("<|im_end|>\n")
                    Role.USER -> append("<|im_start|>user\n").append(m.content).append("<|im_end|>\n")
                    Role.ASSISTANT -> append("<|im_start|>assistant\n").append(m.content).append("<|im_end|>\n")
                    Role.TOOL ->
                        append("<|im_start|>user\n<tool_response>\n")
                            .append(m.content)
                            .append("\n</tool_response><|im_end|>\n")
                }
            }
            if (addGenerationPrompt) append("<|im_start|>assistant\n")
        }
    },

    /** Llama 3.x Instruct. */
    LLAMA3(listOf("<|eot_id|>", "<|end_of_text|>", "<|start_header_id|>", "<tool_response>")) {
        override fun format(
            messages: List<ChatMessage>,
            addGenerationPrompt: Boolean,
        ) = buildString {
            append("<|begin_of_text|>")
            for (m in messages) {
                val (role, body) =
                    when (m.role) {
                        Role.SYSTEM -> "system" to m.content
                        Role.USER -> "user" to m.content
                        Role.ASSISTANT -> "assistant" to m.content
                        Role.TOOL -> "ipython" to "<tool_response>\n${m.content}\n</tool_response>"
                    }
                append("<|start_header_id|>")
                    .append(role)
                    .append("<|end_header_id|>\n\n")
                    .append(body)
                    .append("<|eot_id|>")
            }
            if (addGenerationPrompt) append("<|start_header_id|>assistant<|end_header_id|>\n\n")
        }
    },

    /** Gemma 2/3 IT: no system role, so the system prompt is prepended to the first user turn. */
    GEMMA(listOf("<end_of_turn>", "<start_of_turn>", "<tool_response>")) {
        override fun format(
            messages: List<ChatMessage>,
            addGenerationPrompt: Boolean,
        ) = buildString {
            append("<bos>")
            var pendingSystem = messages.filter { it.role == Role.SYSTEM }.joinToString("\n\n") { it.content }
            for (m in messages) {
                if (m.role == Role.SYSTEM) continue
                val role = if (m.role == Role.ASSISTANT) "model" else "user"
                var body = if (m.role == Role.TOOL) "<tool_response>\n${m.content}\n</tool_response>" else m.content
                if (role == "user" && pendingSystem.isNotEmpty()) {
                    body = "$pendingSystem\n\n$body"
                    pendingSystem = ""
                }
                append("<start_of_turn>")
                    .append(role)
                    .append('\n')
                    .append(body)
                    .append("<end_of_turn>\n")
            }
            if (addGenerationPrompt) append("<start_of_turn>model\n")
        }
    }, ;

    abstract fun format(
        messages: List<ChatMessage>,
        addGenerationPrompt: Boolean = true,
    ): String
}
