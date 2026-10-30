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
     * If true (the default), [ToolRegistry.dispatch] refuses to run this tool until the user approved the exact
     * call on a visible card (see [ApprovalRequest] / [Approval]). Only read-only tools (list_*) may return false.
     */
    val requiresConfirmation: Boolean get() = true

    /**
     * Whether the user may turn on "don't ask again" for this tool ([ToolRegistry.setAutoApprove]). Off by default.
     * Must stay false for downloads, calls (dial) and calendar writes; the registry also hard-refuses
     * [ToolNames.NEVER_AUTO_APPROVE] regardless of this flag.
     */
    val allowsAutoApprove: Boolean get() = false

    /**
     * Short human text for the approval card, completing "Maya wants to: ...", e.g. "set a reminder for 6 PM".
     * Must not throw; fall back to something generic for unparseable args.
     */
    fun approvalSummary(argsJson: String): String = "use $name"

    /**
     * Called by [ToolRegistry.dispatch] *before* it creates an [ApprovalRequest] for this call, so a tool can resolve
     * what the call refers to right now and pin the card to it (e.g. cancel_reminder turns `{"text":"mom"}` into the
     * matching reminder's `{"id":...}`). The bound args are what [ApprovalRequest.argsJson] carries, what
     * [approvalSummary] describes, and exactly what runs once approved.
     *
     * Return [ApprovalBinding.Reject] to answer without a card (nothing to approve: no match, ambiguous, bad args).
     * Default: bind the args unchanged. Must not throw (a throw is treated as "bind unchanged").
     */
    fun bindForApproval(argsJson: String): ApprovalBinding = ApprovalBinding.Bind(argsJson)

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
    /** Non-null: nothing ran; show this card and dispatch again with the user's [Approval]. Implies ok=false. */
    val approvalRequest: ApprovalRequest? = null,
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
    const val LIST_NOTES = "list_notes"
    const val LIST_REMINDERS = "list_reminders"
    const val CANCEL_REMINDER = "cancel_reminder"
    const val DELETE_NOTE = "delete_note"

    // Planned (overlay PR); reserved here so the auto-approve deny-list covers them from day one.
    const val OPEN_SETTINGS = "open_settings"
    const val DIAL = "dial"
    const val DOWNLOAD_FILE = "download_file"

    val ALL =
        listOf(
            SET_REMINDER,
            SET_ALARM,
            START_TIMER,
            ADD_CALENDAR_EVENT,
            CREATE_NOTE,
            OPEN_APP,
            LIST_NOTES,
            LIST_REMINDERS,
            CANCEL_REMINDER,
            DELETE_NOTE,
        )

    /** "Don't ask again" can never be enabled for these (downloads, calls, calendar writes). Lead decision 2. */
    val NEVER_AUTO_APPROVE = setOf(ADD_CALENDAR_EVENT, DIAL, DOWNLOAD_FILE)
}
