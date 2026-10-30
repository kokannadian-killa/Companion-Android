package com.kokannadian.companion.chat

/**
 * Spots replies that say a state-changing action already happened ("I've set your alarm",
 * "Your reminder is set", "Done!"). [ChatController] only lets such a line through when the tool's
 * ToolResult came back ok=true in the same turn; otherwise it swaps in a "not done yet" line.
 *
 * Deliberately broad: a false positive costs one hedged sentence, a false negative tells the user
 * something happened when it didn't. Future/conditional phrasing ("I'll set", "Want me to set",
 * "I couldn't set") is not a claim.
 */
object ActionClaims {
    private const val VERBS =
        "set|added|scheduled|created|saved|started|booked|opened|turned on|switched on|sent|deleted|cancelled|canceled|changed|updated|noted"
    private const val THINGS = "alarm|reminder|timer|event|note|meeting|appointment|calendar|message|text"

    private val patterns =
        listOf(
            // "I've set", "I have added", "I just started", "I set" (not "should I set", "can I add")
            Regex(
                """(?<!\b(?:should|shall|can|could|may|might|would|will|do|did|if) )\bi(?:'ve| have)?\s+(?:just\s+|already\s+|now\s+)?(?:$VERBS)\b""",
            ),
            // "your alarm is set", "the reminder's been added", "event has been created", "timer's running"
            Regex("""\b(?:$THINGS)s?(?:'s| is| are| has been| have been)\s+(?:been\s+|now\s+|all\s+)?(?:$VERBS|running|ready|done|on)\b"""),
            // Sentence-initial "Done!", "All set", "Started a timer", "Saved it"; "Consider it handled", "It's on your calendar"
            Regex("""(?:^|[.!?]\s*)(?:done|all set|all done|locked in|booked|started|added|saved|scheduled|created|noted)\b"""),
            Regex(
                """\b(?:consider it (?:done|handled)|it'?s on your calendar|on your calendar for|is on your calendar|alarm set|reminder set|timer started)\b""",
            ),
        )

    fun claimsDone(text: String): Boolean {
        val t = text.lowercase().replace('’', '\'')
        return patterns.any { it.containsMatchIn(t) }
    }
}
