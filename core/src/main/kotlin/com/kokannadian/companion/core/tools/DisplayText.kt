package com.kokannadian.companion.core.tools

/**
 * Marker for typed, user-facing text a tool attaches next to its English model text ([ToolResult.display],
 * [ToolResult.itemDisplay], [ApprovalRequest.display]). The feature module that defines the concrete types also
 * renders them in the user's language (e.g. :actions' ToolCopy); a screen that can't render a type shows the English
 * [ToolResult.message] / [ApprovalRequest.summary] instead.
 *
 * Nothing here is ever sent to the model: the model only sees tool schemas, args, [ToolResult.message] and
 * [ToolResult.data], which stay English and unchanged.
 */
interface DisplayText
