package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.core.llm.ToolCall

/**
 * Tool-calling wire format (Qwen2.5 native, also explained in the system prompt for other families):
 *
 *     <tool_call>
 *     {"name": "set_reminder", "arguments": {"text": "call mum", "at": "2026-10-29T17:00"}}
 *     </tool_call>
 *
 * `arguments` must be a JSON object matching the tool's parametersJsonSchema (docs/TOOLS.md).
 * Malformed calls are dropped (the visible text is kept), never dispatched.
 */
object ToolCallParser {
    private val block = Regex("<tool_call>\\s*(.*?)\\s*(</tool_call>|$)", RegexOption.DOT_MATCHES_ALL)

    data class Parsed(
        val visibleText: String,
        val calls: List<ToolCall>,
    )

    fun parse(raw: String): Parsed {
        val calls = mutableListOf<ToolCall>()
        for (m in block.findAll(raw)) {
            val obj = MiniJson.parseObject(m.groupValues[1].trim()) ?: continue
            val name = obj["name"] as? String ?: continue
            val args =
                when (val a = obj["arguments"] ?: obj["parameters"]) {
                    is Map<*, *> -> MiniJson.write(a)
                    is String -> a.takeIf { MiniJson.parseObject(it) != null } ?: continue // some models double-encode
                    null -> "{}"
                    else -> continue
                }
            calls += ToolCall(name, args)
        }
        val visible = raw.replace(block, "").trim()
        return Parsed(visible, calls)
    }

    /** Qwen2.5-style `<tools>` block listing each tool as an OpenAI-style function signature. */
    fun toolsJson(tools: List<com.kokannadian.companion.core.tools.CompanionTool>): String =
        tools.joinToString(",\n", "[\n", "\n]") { t ->
            """{"type":"function","function":{"name":${MiniJson.quote(
                t.name,
            )},"description":${MiniJson.quote(t.description)},"parameters":${t.parametersJsonSchema}}}"""
        }
}
