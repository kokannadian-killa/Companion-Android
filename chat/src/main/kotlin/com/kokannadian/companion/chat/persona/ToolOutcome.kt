package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult

/**
 * What a tool call actually achieved, read from its [ToolResult] (never from the persona line or the model's prose).
 * [PersonaLines] picks its wording by this kind, so a line can never claim more than the result does:
 * a calendar screen that was only opened and pre-filled is [OPENED_FOR_YOU], not "added".
 */
enum class ToolOutcome {
    /** ok, and the change itself happened (reminder stored, alarm/timer handed to the clock app, note saved). */
    DONE,

    /** ok, but we only opened a screen; the user finishes there (calendar insert screen, an app, a Play Store page). */
    OPENED_FOR_YOU,

    /** Nothing ran: the Allow/Deny card is showing. */
    NEEDS_CONFIRMATION,

    /** Nothing ran (yet): an Android permission is needed first. */
    NEEDS_PERMISSION,

    /** Nothing ran: the tool failed. */
    FAILED,

    /** Nothing ran: the user said no (Deny, or refused the permission). Never produced by a tool. */
    DENIED,
    ;

    companion object {
        /** Tools whose ok result means "a screen is open for you", not "it's done". */
        val OPENS_A_SCREEN: Set<String> = setOf(ToolNames.ADD_CALENDAR_EVENT, ToolNames.OPEN_APP, ToolNames.GET_APP)

        fun of(
            toolName: String,
            r: ToolResult,
        ): ToolOutcome =
            when {
                r.approvalRequest != null -> NEEDS_CONFIRMATION
                r.needsPermission != null -> NEEDS_PERMISSION
                !r.ok -> FAILED
                toolName in OPENS_A_SCREEN -> OPENED_FOR_YOU
                else -> DONE
            }

        /**
         * Completion wording: "added", "booked", "sent", "scheduled", "saved", "created", "is on your calendar", and "set"
         * unless it's the future or a refusal ("want me to set", "I'll set", "couldn't set"). A negated word ("I haven't
         * saved it", "not added", "never booked") claims nothing. Only a [DONE] outcome may be shown with one of these.
         */
        val COMPLETION_CLAIM =
            Regex(
                """(?<!n't )(?<!\bnot )(?<!\bnever )\b(?:added|booked|sent|scheduled|saved|created)\b|""" +
                    """(?<!\bto )(?<!n't )(?<!\bI'll )(?<!\bwill )\bset\b|""" +
                    """\b(?:is|it's) on your calendar\b""",
                RegexOption.IGNORE_CASE,
            )

        fun claimsCompletion(text: String): Boolean = COMPLETION_CLAIM.containsMatchIn(text.replace('’', '\''))
    }
}
