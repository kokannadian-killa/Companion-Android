package com.kokannadian.companion.core.tools

import kotlinx.coroutines.CancellationException

/** Thread-safe registry the chat engine uses to list and dispatch tools by name. */
class ToolRegistry(
    tools: Iterable<CompanionTool> = emptyList(),
) {
    private val tools = LinkedHashMap<String, CompanionTool>()

    init {
        tools.forEach(::register)
    }

    @Synchronized
    fun register(tool: CompanionTool) {
        require(tool.name.matches(Regex("[a-z][a-z0-9_]*"))) { "Tool name must be snake_case: ${tool.name}" }
        require(tool.name !in tools) { "Duplicate tool: ${tool.name}" }
        tools[tool.name] = tool
    }

    @Synchronized
    fun get(name: String): CompanionTool? = tools[name]

    @Synchronized
    fun all(): List<CompanionTool> = tools.values.toList()

    /** Calls the tool; unknown names and exceptions become ok=false results (never throws, except cancellation). */
    suspend fun dispatch(
        name: String,
        argsJson: String,
    ): ToolResult {
        val tool = get(name) ?: return ToolResult.failure("Unknown tool: $name")
        return try {
            tool.invoke(argsJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ToolResult.failure("Tool $name failed: ${e.message ?: e::class.simpleName}")
        }
    }
}
