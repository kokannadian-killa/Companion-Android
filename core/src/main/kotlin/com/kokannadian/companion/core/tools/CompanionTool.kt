package com.kokannadian.companion.core.tools

/**
 * A single on-device capability the chat layer can call ("intent -> action" tool layer).
 *
 * Implementations live in feature modules (e.g. :actions); the chat engine only sees this
 * contract via [ToolRegistry]. See docs/TOOLS.md.
 */
interface CompanionTool {
    /** Stable snake_case id the LLM emits, e.g. "set_reminder". See [ToolNames]. */
    val name: String

    /** One or two sentences telling the model when to use this tool. */
    val description: String

    /** JSON Schema (draft 2020-12 subset, type "object") describing [invoke]'s argsJson. */
    val parametersJsonSchema: String

    /**
     * If true, the UI must show the user what is about to happen and get an explicit "yes"
     * before [invoke] is called (e.g. creating a calendar event on their real calendar).
     */
    val requiresConfirmation: Boolean get() = false

    /** Execute with a JSON object matching [parametersJsonSchema]. Must not throw; return ok=false instead. */
    suspend fun invoke(argsJson: String): ToolResult
}

/**
 * Outcome of a tool call.
 *
 * @param ok whether the action actually happened.
 * @param message short human-readable summary the persona can paraphrase back to the user.
 * @param data optional machine-readable JSON payload (e.g. created ids).
 * @param needsPermission Android permission name (e.g. "android.permission.READ_CALENDAR"/
 *   "android.permission.POST_NOTIFICATIONS") the user must grant before this can succeed;
 *   non-null implies ok=false and the UI should request it, then retry.
 */
data class ToolResult(
    val ok: Boolean,
    val message: String,
    val data: String? = null,
    val needsPermission: String? = null,
) {
    companion object {
        fun success(
            message: String,
            data: String? = null,
        ) = ToolResult(true, message, data)

        fun failure(message: String) = ToolResult(false, message)

        fun permissionRequired(
            permission: String,
            message: String,
        ) = ToolResult(false, message, needsPermission = permission)
    }
}

/** Canonical names of the planned tools. */
object ToolNames {
    const val SET_REMINDER = "set_reminder"
    const val SET_ALARM = "set_alarm"
    const val START_TIMER = "start_timer"
    const val ADD_CALENDAR_EVENT = "add_calendar_event"
    const val CREATE_NOTE = "create_note"
    const val OPEN_APP = "open_app"

    val ALL = listOf(SET_REMINDER, SET_ALARM, START_TIMER, ADD_CALENDAR_EVENT, CREATE_NOTE, OPEN_APP)
}
