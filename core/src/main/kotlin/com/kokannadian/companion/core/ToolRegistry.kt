// TEMPORARY STUB: mirrors the lead's :core contract. Drop on rebase onto the real :core.
package com.kokannadian.companion.core

import kotlin.coroutines.cancellation.CancellationException

class ToolRegistry {
    private val tools = LinkedHashMap<String, CompanionTool>()

    @Synchronized
    fun register(tool: CompanionTool): ToolRegistry {
        require(tool.name !in tools) { "Duplicate tool name: ${tool.name}" }
        tools[tool.name] = tool
        return this
    }

    @Synchronized
    fun list(): List<CompanionTool> = tools.values.toList()

    @Synchronized
    fun get(name: String): CompanionTool? = tools[name]

    suspend fun invoke(name: String, argsJson: String): ToolResult {
        val tool = get(name)
            ?: return ToolResult(ok = false, message = "I don't know how to do that yet.", data = """{"error":"unknown_tool","name":${quote(name)}}""")
        return try {
            tool.invoke(argsJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ToolResult(ok = false, message = "Something went wrong running $name.", data = """{"error":"internal","detail":${quote(e.toString())}}""")
        }
    }

    private fun quote(s: String): String = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> append("\\r"); '\t' -> append("\\t")
            else -> if (c < ' ') append(String.format("\\u%04x", c.code)) else append(c)
        }
        append('"')
    }
}
