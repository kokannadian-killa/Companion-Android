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
 * Malformed calls are never dispatched: they are left out of [Parsed.calls] and counted in
 * [Parsed.invalidCalls], so the caller knows the model tried a tool and can say it didn't work
 * instead of showing the model's own "Done!" prose.
 */
object ToolCallParser {
    private val block = Regex("<tool_call>\\s*(.*?)\\s*(</tool_call>|$)", RegexOption.DOT_MATCHES_ALL)

    data class Parsed(
        val visibleText: String,
        val calls: List<ToolCall>,
        /** `<tool_call>` blocks that could not be parsed into a name + JSON-object arguments. */
        val invalidCalls: Int = 0,
    )

    /** Name used for a placeholder [ToolCall] standing in for an unparseable block (never a real tool). */
    const val INVALID_CALL = "__invalid_tool_call__"

    fun parse(raw: String): Parsed {
        val calls = mutableListOf<ToolCall>()
        var invalid = 0
        for (m in block.findAll(raw)) {
            val call = parseCall(m.groupValues[1].trim())
            if (call != null) calls += call else invalid++
        }
        val visible = raw.replace(block, "").trim()
        return Parsed(visible, calls, invalid)
    }

    private fun parseCall(body: String): ToolCall? {
        val obj = MiniJson.parseObject(body) ?: return null
        val name = (obj["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val args =
            when (val a = obj["arguments"] ?: obj["parameters"]) {
                is Map<*, *> -> MiniJson.write(a)
                is String -> a.takeIf { MiniJson.parseObject(it) != null } ?: return null // some models double-encode
                null -> "{}"
                else -> return null
            }
        return ToolCall(name, args)
    }

    /** Qwen2.5-style `<tools>` block listing each tool as an OpenAI-style function signature. */
    fun toolsJson(tools: List<com.kokannadian.companion.core.tools.CompanionTool>): String =
        tools.joinToString(",\n", "[\n", "\n]") { t ->
            """{"type":"function","function":{"name":${MiniJson.quote(
                t.name,
            )},"description":${MiniJson.quote(t.description)},"parameters":${t.parametersJsonSchema}}}"""
        }
}
