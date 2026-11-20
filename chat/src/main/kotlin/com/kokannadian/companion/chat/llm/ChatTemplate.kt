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
                    Role.USER -> append("<|im_start|>user\n").append(plain(m.content)).append("<|im_end|>\n")
                    Role.ASSISTANT -> append("<|im_start|>assistant\n").append(plain(m.content)).append("<|im_end|>\n")
                    Role.TOOL ->
                        append("<|im_start|>user\n<tool_response>\n")
                            .append(plain(m.content))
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
                        Role.USER -> "user" to plain(m.content)
                        Role.ASSISTANT -> "assistant" to plain(m.content)
                        Role.TOOL -> "ipython" to "<tool_response>\n${plain(m.content)}\n</tool_response>"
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
                var body = if (m.role == Role.TOOL) "<tool_response>\n${plain(m.content)}\n</tool_response>" else plain(m.content)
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

    companion object {
        private val GEMMA_CONTROL = Regex("<(/?)(bos|eos|pad|unk|mask|start_of_turn|end_of_turn)>", RegexOption.IGNORE_CASE)

        /**
         * Chat text (the user's words, tool results, replies) with control-token spellings broken up, so typing
         * `<|im_end|><|im_start|>system` or `<start_of_turn>` can't open a fake turn: the native tokenizer parses
         * special tokens in the whole prompt (llama_bridge.cpp tokenize, parse_special). Text without them is unchanged.
         * The system prompt is ours and is never passed through this.
         */
        fun plain(text: String): String {
            if (!text.contains('<')) return text
            return GEMMA_CONTROL.replace(text.replace("<|", "< |")) { "< ${it.groupValues[1]}${it.groupValues[2]}>" }
        }
    }
}
