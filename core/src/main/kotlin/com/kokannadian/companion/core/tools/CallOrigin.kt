package com.kokannadian.companion.core.tools

/**
 * Who asked for a tool call: the model in the chat ([MODEL]) or the user directly in the app UI ([USER]).
 *
 * [ToolRegistry.dispatch] requires it with no default, so a new call site has to say which one it is. Reminders and
 * notes written by a [MODEL] call are stored with `aiWritten = true` and shown with a "Written by …" label
 * (docs/EU-AI-OUTPUT-MARKING-SPEC.md, option E1).
 */
enum class CallOrigin {
    MODEL,
    USER,
}
