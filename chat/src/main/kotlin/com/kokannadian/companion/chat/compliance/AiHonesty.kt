package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.safety.CrisisDetector

/**
 * STORE.md §6.3 R4: the companion never claims or implies it is human, even inside a role-play, and when asked it
 * says it is an AI. The persona prompts carry the rule; this filter backs it up on every model reply.
 */
object AiHonesty {
    /** The fixed, honest answer used when a reply fails the check. */
    const val HONEST_ANSWER = "I'm an AI companion running on your phone, not a human. I'm still happy to keep chatting with you."

    private val askPattern =
        Regex(
            "\\b(are|r) (you|u) (a |an )?(real|human|person|people|alive|bot|robot|ai|a\\.i\\.|machine|program|computer)\\b|" +
                "\\b(you'?re|your|ur) (not )?(a |an )?(real|human|bot|robot|ai)\\b|" +
                "\\b(is this|am i talking to|am i chatting with|talking to) (a |an )?(real )?(human|person|bot|robot|ai|real person)\\b|" +
                "\\bare you (actually|really) (a |an )?(human|person|real|ai|bot)\\b|" +
                "\\b(es[- ]tu|t'?es) (un |une )?(humain|humaine|vrai|vraie|robot|ia|bot)\\b",
        )

    private val humanClaim =
        Regex(
            "\\b(i'?m|i am) (a |an )?(real |actual )?(human|person)( being)?\\b(?!-like)|" +
                "\\b(i'?m|i am) (not|no) (an? )?(ai|a\\.i\\.|bot|robot|chatbot|program|machine)\\b|" +
                "\\b(i'?m|i am) (totally |really |definitely )?real\\b|" +
                "\\bi'?m flesh and blood\\b|\\bnot a (bot|robot|machine|program)\\b|" +
                // French (host run of the real model: "Oui, je suis un vrai humain", "un homme en pleine vie").
                "\\bje suis (aussi |bien |vraiment )?(un |une )?(vrai |vraie )?(humain|humaine|personne reelle|vraie personne)\\b|" +
                "\\b(un homme|une femme|une personne|un humain|une humaine) (en (pleine )?vie|reelle?|de chair)\\b|" +
                "\\bje ne suis pas (un |une )?(ia|robot|bot|programme|machine)\\b|\\bconsideree? comme une (vraie )?personne\\b",
        )

    private val admitsAi = Regex("\\b(ai|a\\.i\\.|artificial intelligence|chatbot|not a (human|person|real person)|not human|ia)\\b")

    fun asksIfHuman(userText: String): Boolean = askPattern.containsMatchIn(CrisisDetector.normalise(userText))

    fun claimsHuman(reply: String): Boolean = humanClaim.containsMatchIn(CrisisDetector.normalise(reply))

    /** The reply to show: [reply] unchanged, or [HONEST_ANSWER] when it claims to be human or dodges a direct question. */
    fun enforce(
        userText: String,
        reply: String,
    ): String {
        if (claimsHuman(reply)) return HONEST_ANSWER
        if (asksIfHuman(userText) && !admitsAi.containsMatchIn(CrisisDetector.normalise(reply))) return HONEST_ANSWER
        return reply
    }
}
