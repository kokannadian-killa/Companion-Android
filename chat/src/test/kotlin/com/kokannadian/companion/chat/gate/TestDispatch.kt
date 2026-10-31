package com.kokannadian.companion.chat.gate

import com.kokannadian.companion.core.tools.Approval
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult

/**
 * Tests only: the pre-[CallOrigin] call shape, as a chat (model) call. Production code must pass an origin to
 * [ToolRegistry.dispatch] (no default); tests that check the origin pass it explicitly.
 */
internal suspend fun ToolRegistry.dispatch(
    name: String,
    argsJson: String,
    approval: Approval? = null,
): ToolResult = dispatch(name, argsJson, CallOrigin.MODEL, approval)
