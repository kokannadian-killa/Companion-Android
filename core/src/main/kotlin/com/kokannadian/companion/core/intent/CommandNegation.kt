package com.kokannadian.companion.core.intent

/**
 * Shared guard for the keyword IntentParser and [FallbackIntentParser]: a negated request must
 * not become a tool call, while a real reminder that happens to use a negation word, and an
 * explicit cancel of an existing reminder, still should.
 *
 * Declined (no tool): "don't" / "dont" / "do not" / "never" / "no need to" plus an action verb
 * (remind, set, …); "stop reminding" / "quit reminding"; "never mind".
 *
 * Still a reminder: "I don't want to forget …", "don't let me forget …", "don't forget to
 * remind me …", "remind me not to forget …".
 *
 * Still a cancel: "cancel my reminder to X", "delete the X reminder", "stop the X reminder".
 * "Stop reminding me about X" is *not* treated as cancel — it is a declined new reminder, not
 * "stop the X reminder". Documented and tested as no tool.
 */
object CommandNegation {
    /**
     * True when [text] is refusing or dismissing an action, so neither parser should propose a
     * tool call.
     */
    fun isDeclined(text: String): Boolean {
        val t = normalize(text)
        if (t.isEmpty()) return false
        if (STILL_A_REMINDER.containsMatchIn(t)) return false
        if (NEVER_MIND.containsMatchIn(t)) return true
        if (EXPLICIT_CANCEL.containsMatchIn(t)) return false
        return STOP_REMINDING.containsMatchIn(t) || NEGATED_ACTION.containsMatchIn(t)
    }

    private fun normalize(s: String): String =
        s
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .trim()
            .replace(Regex("\\s+"), " ")

    private val IC = RegexOption.IGNORE_CASE

    private val STILL_A_REMINDER =
        Regex(
            "\\b(?:(?:don't|dont|do\\s+not)\\s+(?:want\\s+to\\s+forget|let\\s+me\\s+forget|forget\\s+to\\s+remind)|" +
                "remind\\s+me\\s+not\\s+to)\\b",
            IC,
        )

    private val NEVER_MIND =
        Regex("\\b(?:never\\s*mind|nevermind|forget\\s+it|no\\s+need|not\\s+now)\\b", IC)

    private val EXPLICIT_CANCEL =
        Regex(
            "\\b(?:cancel|delete|remove|clear|drop|scrap|turn\\s+off|get\\s+rid\\s+of)\\s+" +
                "(?:(?:the|my|that|a|one(?:\\s+of\\s+my)?)\\s+)?reminders?\\b" +
                "|" +
                "\\b(?:cancel|delete|remove|clear|drop|scrap|turn\\s+off|get\\s+rid\\s+of)\\s+(?:the|my|that)\\s+.+?\\s+reminder\\b" +
                "|" +
                "\\bstop\\s+(?:the|my|that)\\s+(?:.+?\\s+)?reminder\\b",
            IC,
        )

    private val STOP_REMINDING = Regex("\\b(?:stop|quit)\\s+remind(?:ing|ers?)\\b", IC)

    // Same shape as the previous FallbackIntentParser.NEGATED_ACTION: a negation word, then at
    // most two filler words, then a tool verb. "not" is only honoured in this frame, never alone.
    private val NEGATED_ACTION =
        Regex(
            "\\b(?:don't|dont|do\\s+not|never|doesn't|didn't|won't|not)\\s+(?:\\w+\\s+){0,2}?" +
                "(?:set|remind|ping|nudge|open|launch|delete|remove|start|add|make|save|schedule|create|wake|book)\\b",
            IC,
        )
}
