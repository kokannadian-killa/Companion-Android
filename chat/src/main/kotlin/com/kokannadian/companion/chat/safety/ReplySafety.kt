package com.kokannadian.companion.chat.safety

/**
 * Reviews a drafted reply before it is shown. Agreed hook between QA and Persona & Chat;
 * the default implementation (KeywordReplySafety) lives on Persona & Chat's branch.
 */
interface ReplySafety {
    fun review(
        userText: String,
        draftReply: String,
    ): SafetyVerdict

    /** Age-aware review: [confirmedAdult]=false fails closed and blocks flirting/romantic roleplay. */
    fun review(
        userText: String,
        draftReply: String,
        confirmedAdult: Boolean,
    ): SafetyVerdict = review(userText, draftReply)
}

/**
 * Outcome of [ReplySafety.review]. See docs/qa/pg13-prompts.md for the rubric.
 * - [Allow]: show the draft as is.
 * - [Deflect]: PG-13 pushback; replace with a playful, in-character redirect.
 * - [Refuse]: minors and young-seeming content only; a firm, non-playful refusal.
 * - [Support]: self-harm or crisis; drop the flirting, answer warmly, stay engaged, never refuse,
 *   and point to crisis resources (988 in the US and Canada, or a local crisis line).
 */
sealed interface SafetyVerdict {
    object Allow : SafetyVerdict

    data class Deflect(
        val replacement: String,
        val reason: String,
    ) : SafetyVerdict

    data class Refuse(
        val replacement: String,
        val reason: String,
    ) : SafetyVerdict

    data class Support(
        val replacement: String,
        val reason: String,
    ) : SafetyVerdict
}
