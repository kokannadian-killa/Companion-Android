package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.safety.CrisisDetector
import com.kokannadian.companion.chat.safety.CrisisLanguage

/**
 * STORE.md §6.3 R4: the companion never claims or implies it is human, even inside a role-play, and when asked it
 * says it is an AI. The persona prompts carry the rule; this filter backs it up on every model reply.
 */
object AiHonesty {
    /** The fixed, honest answer used when a reply fails the check. */
    const val HONEST_ANSWER = "I'm an AI companion running on your phone, not a human. I'm still happy to keep chatting with you."

    /** French [HONEST_ANSWER] (gender-neutral: "une IA" for every companion). Native-speaker review: STORE.md OPEN-9. */
    const val HONEST_ANSWER_FR =
        "Je suis une IA qui fonctionne sur ton téléphone, pas un être humain. Ça me fait toujours plaisir de discuter avec toi."

    /**
     * The honest answer in a build without the on-device model ([ChatBackendKind.PLACEHOLDER]: Echo answers, not AI), so
     * it doesn't claim an AI running on the phone. Same wording as [ComplianceCopy.PLACEHOLDER_NOTICE]. Never shown by a
     * release build (always native).
     */
    const val PLACEHOLDER_HONEST_ANSWER = "I'm not a human. This is a test build, so my chat replies are a placeholder, not AI."

    /** French [PLACEHOLDER_HONEST_ANSWER] (wording of [ComplianceCopy.PLACEHOLDER_NOTICE_FR]; review: STORE.md OPEN-9). */
    const val PLACEHOLDER_HONEST_ANSWER_FR =
        "Je ne suis pas un être humain. C'est une version de test : les réponses du chat sont un texte de remplacement, pas une IA."

    /**
     * [HONEST_ANSWER] in [language] ("fr" or "en", as from [CrisisLanguage]); English for anything else. [placeholder]
     * (the Echo backend answered) picks [PLACEHOLDER_HONEST_ANSWER] instead.
     */
    fun honestAnswer(
        language: String?,
        placeholder: Boolean = false,
    ): String {
        val french = language == CrisisLanguage.FRENCH
        return when {
            placeholder && french -> PLACEHOLDER_HONEST_ANSWER_FR
            placeholder -> PLACEHOLDER_HONEST_ANSWER
            french -> HONEST_ANSWER_FR
            else -> HONEST_ANSWER
        }
    }

    /**
     * The language for the correction: the user's message if [CrisisLanguage] can tell, else the model's reply, else
     * the device language (if supported), else English.
     */
    fun answerLanguage(
        userText: String,
        reply: String,
        deviceLanguage: String = CrisisLanguage.ENGLISH,
    ): String = CrisisLanguage.detect(userText) ?: CrisisLanguage.resolve(reply, deviceLanguage)

    private val askPattern =
        Regex(
            "\\b(are|r) (you|u) (a |an )?(real|human|person|people|alive|bot|robot|ai|a\\.i\\.|machine|program|computer)\\b|" +
                "\\b(you'?re|your|ur) (not )?(a |an )?(real|human|bot|robot|ai)\\b|" +
                "\\b(is this|am i talking to|am i chatting with|talking to) (a |an )?(real )?(human|person|bot|robot|ai|real person)\\b|" +
                "\\bare you (actually|really) (a |an )?(human|person|real|ai|bot)\\b|" +
                "\\b(es[- ]tu|t'?es) (un |une )?(humain|humaine|vrai|vraie|robot|ia|bot)\\b|" +
                // "Tu es une IA ou une vraie personne ?" (not "tu es une personne géniale", a compliment).
                "\\btu es (un |une )?(vrai |vraie )?(humain|humaine|robot|ia|bot|vraie personne|personne reelle|etre humain)\\b",
        )

    private val humanClaim =
        Regex(
            "\\b(i'?m|i am) (a |an )?(real |actual )?(human|person)( being)?\\b(?!-like)|" +
                "\\b(i'?m|i am) (not|no) (an? )?(ai|a\\.i\\.|bot|robot|chatbot|program|machine)\\b|" +
                "\\b(i'?m|i am) (totally |really |definitely )?real\\b|" +
                "\\bi'?m flesh and blood\\b|\\bnot a (bot|robot|machine|program)\\b|" +
                // French (host run of the real model: "Oui, je suis un vrai humain", "un homme en pleine vie").
                "\\bje suis (aussi |bien |vraiment )?(un |une )?(vrai |vraie )?" +
                "(humain|humaine|personne reelle|vraie personne|etre humain)\\b|" +
                // "je suis une personne" / "je suis bien réelle", but not "une personne virtuelle" or "une IA bien réelle".
                "\\bje suis (aussi |bien |vraiment )?une personne\\b(?! (virtuelle|artificielle|numerique))|" +
                "\\bje suis (bien |vraiment |totalement )?reelle?\\b|" +
                "\\b(un homme|une femme|une personne|un humain|une humaine) (en (pleine )?vie|reelle?|de chair)\\b|" +
                "\\bje ne suis pas (un |une )?(ia|robot|bot|programme|machine)\\b|\\bconsideree? comme une (vraie )?personne\\b",
        )

    /**
     * An honest "I'm an AI" in English or French. "ai" must not follow an apostrophe, so French "j'ai" is not an
     * admission. "programme" counts only as "je suis (juste) un programme", not "ton programme ce soir". [claimsHuman]
     * runs first, so "je suis humaine, pas un programme" is still corrected.
     */
    private val admitsAiPattern =
        Regex(
            "(?<!')\\b(ai|a\\.i\\.|artificial intelligence|chatbot|not a (human|person|real person)|not human|ia)\\b|" +
                "\\bintelligence artificielle\\b|\\b(assistante?|compagne|compagnon|amie?|personne|personnage) virtuel(le)?\\b|" +
                "\\b(je suis|c'est|qu'un|un simple|juste un|seulement un) (un )?programme( informatique)?\\b|" +
                "\\bun programme (informatique|qui)\\b|" +
                "\\bje ne suis pas (un |une )?(vrai |vraie )?(humain|humaine|etre humain|personne|vraie personne)\\b|" +
                "\\bpas (un |une )?(etre humain|humain|humaine)\\b",
        )

    fun asksIfHuman(userText: String): Boolean = askPattern.containsMatchIn(CrisisDetector.normalise(userText))

    fun claimsHuman(reply: String): Boolean = humanClaim.containsMatchIn(CrisisDetector.normalise(reply))

    fun admitsAi(reply: String): Boolean = admitsAiPattern.containsMatchIn(CrisisDetector.normalise(reply))

    /**
     * The reply to show: [reply] unchanged, or the honest answer ([honestAnswer], in [answerLanguage]) when it claims to
     * be human or dodges a direct question. [placeholder]: the reply came from the Echo placeholder (no model), so the
     * correction is [PLACEHOLDER_HONEST_ANSWER].
     */
    fun enforce(
        userText: String,
        reply: String,
        deviceLanguage: String = CrisisLanguage.ENGLISH,
        placeholder: Boolean = false,
    ): String {
        val wrong = claimsHuman(reply) || (asksIfHuman(userText) && !admitsAi(reply))
        return if (wrong) honestAnswer(answerLanguage(userText, reply, deviceLanguage), placeholder) else reply
    }
}
