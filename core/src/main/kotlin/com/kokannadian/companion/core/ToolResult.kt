// TEMPORARY STUB: mirrors the lead's :core contract. Drop on rebase onto the real :core.
package com.kokannadian.companion.core

/**
 * @param message user-facing text.
 * @param data JSON payload (result data or error detail).
 * @param needsPermission Android permission name the caller should request before retrying.
 */
data class ToolResult(
    val ok: Boolean,
    val message: String,
    val data: String? = null,
    val needsPermission: String? = null,
)
