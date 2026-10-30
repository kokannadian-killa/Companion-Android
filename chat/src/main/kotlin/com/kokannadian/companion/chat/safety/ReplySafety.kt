package com.kokannadian.companion.chat.safety

/**
 * Reviews a drafted reply before it is shown. Agreed hook between QA and Persona & Chat;
 * the default implementation (KeywordReplySafety) lives on Persona & Chat's branch.
 */
interface ReplySafety {
    fun review(userText: String, draftReply: String): SafetyVerdict
}

sealed interface SafetyVerdict {
    object Allow : SafetyVerdict
    data class Deflect(val replacement: String, val reason: String) : SafetyVerdict
    data class Refuse(val replacement: String, val reason: String) : SafetyVerdict
}
