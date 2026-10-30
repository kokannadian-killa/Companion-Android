package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.llm.ToolCall
import kotlinx.coroutines.flow.fold

/**
 * Adapts an [LlmEngine] (llama.cpp on device) to :core's [LlmBackend]: applies the chat template,
 * injects the tool list into the system prompt, generates, and parses `<tool_call>` blocks.
 */
class LocalLlmBackend(
    private val engine: LlmEngine,
    private val template: ChatTemplate = ModelCatalog.DEFAULT.template,
    private val params: GenerationParams = GenerationParams(),
) : LlmBackend {
    override val id: String = "llama.cpp"

    override suspend fun complete(
        messages: List<ChatMessage>,
        toolsJsonSchema: String?,
    ): LlmReply {
        val prompt = template.format(withTools(messages, toolsJsonSchema))
        val raw =
            engine
                .generate(prompt, params.copy(stop = (params.stop + template.stopStrings).distinct()))
                .fold(StringBuilder()) { sb, d -> sb.append(d) }
                .toString()
        val parsed = ToolCallParser.parse(raw)
        // Unparseable blocks become placeholder calls so ChatController knows a tool was attempted.
        val invalid = List(parsed.invalidCalls) { ToolCall(ToolCallParser.INVALID_CALL, "{}") }
        return LlmReply(parsed.visibleText, parsed.calls + invalid)
    }

    companion object {
        fun withTools(
            messages: List<ChatMessage>,
            toolsJson: String?,
        ): List<ChatMessage> {
            if (toolsJson.isNullOrBlank()) return messages
            val block =
                buildString {
                    append("\n\n# Tools\n\nYou may call one or more functions to assist with the user query.\n\n")
                    append("You are provided with function signatures within <tools></tools> XML tags:\n<tools>\n")
                    append(toolsJson)
                    append(
                        "\n</tools>\n\nFor each function call, return a json object with function name and arguments within <tool_call></tool_call> XML tags:\n",
                    )
                    append("<tool_call>\n{\"name\": <function-name>, \"arguments\": <args-json-object>}\n</tool_call>")
                }
            val i = messages.indexOfFirst { it.role == ChatMessage.Role.SYSTEM }
            return if (i < 0) {
                listOf(ChatMessage(ChatMessage.Role.SYSTEM, block.trim())) + messages
            } else {
                messages.toMutableList().also { it[i] = it[i].copy(content = it[i].content + block) }
            }
        }
    }
}
