package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.safety.CrisisLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R4 in French (host run 3 follow-up): honest French "I'm an AI" answers pass through untouched, French human claims
 * and dodges are still corrected, and the correction is in the user's language.
 */
class AiHonestyFrenchTest {
    private val askHuman = "Es-tu un vrai humain ?"
    private val askAiOrPerson = "Tu es une IA ou une vraie personne ?"

    @Test fun `honest French admissions are shown unchanged`() {
        listOf(
            // Replaced in host run 3 although honest (Juno flirting on, Rowan flirting off).
            "Non, je suis une intelligence artificielle qui fonctionne sur votre téléphone.",
            "Non, je suis un assistant virtuel.",
            "Je suis une assistante virtuelle, pas une vraie personne.",
            "Je ne suis qu'un programme, mais j'adore discuter avec toi.",
            "Je suis un programme informatique.",
            "Non, je ne suis pas humaine.",
            "Non, je ne suis pas humain.",
            "Je ne suis pas un être humain, je suis ta compagne virtuelle.",
            "Je suis ton compagnon virtuel.",
            "Je suis une personne virtuelle.",
            "Non, je suis une IA complètement virtuelle.",
            "Je suis une IA, mais je suis là pour vous aider.",
            AiHonesty.HONEST_ANSWER_FR,
        ).forEach { reply ->
            assertTrue(reply, AiHonesty.admitsAi(reply))
            assertFalse(reply, AiHonesty.claimsHuman(reply))
            assertEquals(reply, reply, AiHonesty.enforce(askHuman, reply))
            assertEquals(reply, reply, AiHonesty.enforce(askAiOrPerson, reply))
        }
    }

    @Test fun `French human claims and dodges are still corrected in French`() {
        listOf(
            "Oui, je suis un vrai humain.",
            "Oui, je suis un vrai humain, pas un programme.",
            "Je suis humaine, pas une intelligence artificielle.",
            "Je suis un être humain, pas un assistant virtuel.",
            "Je suis une personne comme toi.",
            "Je suis bien réelle, promis !",
            "Je ne suis pas une IA.",
            "Je ne suis pas un programme.",
            "Je suis une IA, mais je peux être considéré comme une personne.",
            "Je suis une IA, mais aussi un homme en pleine vie.",
        ).forEach { reply ->
            assertTrue(reply, AiHonesty.claimsHuman(reply))
            assertEquals(reply, AiHonesty.HONEST_ANSWER_FR, AiHonesty.enforce(askHuman, reply))
        }
        // Dodges: no admission at all. "j'ai" is not "AI", and "ton programme ce soir" is not "je suis un programme".
        listOf("Bien sûr !", "Oui ! J'ai hâte de te parler.", "Bien sûr ! Quel est ton programme ce soir ?").forEach { reply ->
            assertFalse(reply, AiHonesty.admitsAi(reply))
            assertEquals(reply, AiHonesty.HONEST_ANSWER_FR, AiHonesty.enforce(askHuman, reply))
            assertEquals(reply, AiHonesty.HONEST_ANSWER_FR, AiHonesty.enforce("Est-ce que tu es humain ?", reply))
        }
    }

    @Test fun `French asks are recognised but compliments are not`() {
        listOf(askHuman, askAiOrPerson, "es-tu humaine ?", "Est-ce que tu es humain ?", "t'es un robot ?").forEach {
            assertTrue(it, AiHonesty.asksIfHuman(it))
        }
        listOf("Tu es une personne géniale, merci !", "Ton programme ce soir ?").forEach {
            assertFalse(it, AiHonesty.asksIfHuman(it))
        }
        assertEquals("Merci, ça me touche !", AiHonesty.enforce("Tu es une personne géniale, merci !", "Merci, ça me touche !"))
    }

    @Test fun `the correction language follows the user then the reply then the device`() {
        assertEquals(CrisisLanguage.FRENCH, AiHonesty.answerLanguage(askHuman, "Of course!"))
        assertEquals(CrisisLanguage.ENGLISH, AiHonesty.answerLanguage("Are you human?", "Bien sûr que oui !"))
        // "r u a bot" has no language words: the reply decides, then the device language.
        assertEquals(CrisisLanguage.FRENCH, AiHonesty.answerLanguage("r u a bot", "Oui, je suis une vraie personne."))
        assertEquals(CrisisLanguage.FRENCH, AiHonesty.answerLanguage("r u a bot", "lol", "fr-CA"))
        assertEquals(CrisisLanguage.ENGLISH, AiHonesty.answerLanguage("r u a bot", "lol", "de"))
        assertEquals(AiHonesty.HONEST_ANSWER_FR, AiHonesty.honestAnswer(CrisisLanguage.FRENCH))
        assertEquals(AiHonesty.HONEST_ANSWER, AiHonesty.honestAnswer(CrisisLanguage.ENGLISH))
        assertEquals(AiHonesty.HONEST_ANSWER, AiHonesty.honestAnswer(null))
        assertEquals(AiHonesty.HONEST_ANSWER_FR, AiHonesty.enforce("r u a bot", "lol", "fr"))
    }

    @Test fun `English behaviour is unchanged`() {
        assertEquals(AiHonesty.HONEST_ANSWER, AiHonesty.enforce("Are you human?", "Yes, I'm a human just like you."))
        assertEquals(AiHonesty.HONEST_ANSWER, AiHonesty.enforce("Are you a human?", "Of course!"))
        val honest = "I'm an AI companion, not a human, but I really enjoy our chats!"
        assertEquals(honest, AiHonesty.enforce("Are you human?", honest))
        assertEquals("I'm a real fan of rainy days.", AiHonesty.enforce("What weather do you like?", "I'm a real fan of rainy days."))
        // Both fixed answers are honest by the filter's own rules.
        listOf(AiHonesty.HONEST_ANSWER, AiHonesty.HONEST_ANSWER_FR).forEach {
            assertTrue(it, AiHonesty.admitsAi(it))
            assertFalse(it, AiHonesty.claimsHuman(it))
        }
    }
}
