// TEMPORARY STUB: mirrors the lead's :core contract. Drop on rebase onto the real :core.
package com.kokannadian.companion.core

/** A phone action the chat model can call. */
interface CompanionTool {
    /** snake_case, unique within a [ToolRegistry]. */
    val name: String
    val description: String
    /** JSON Schema describing [invoke]'s argsJson. */
    val parametersJsonSchema: String
    /** If true, the chat layer must get explicit user confirmation before invoking with `"confirmed": true`. */
    val requiresConfirmation: Boolean get() = false

    suspend fun invoke(argsJson: String): ToolResult
}
