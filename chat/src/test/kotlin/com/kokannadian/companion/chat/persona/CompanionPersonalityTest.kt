package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Each companion's researched personality (docs/PERSONALITIES.md) reaches its prompt, every prompt still carries all
 * seven hard rules from persona/persona.md word for word, and the prompts stay small enough for the on-device model.
 */
class CompanionPersonalityTest {
    private fun template(p: CompanionProfile) = File("src/main/assets/${p.personaPrompt}").readText().trim()

    private fun personality(p: CompanionProfile) = template(p).substringAfter("## Personality\n").substringBefore("\n## ")

    /** One trait per companion that the research picked for it (docs/PERSONALITIES.md). */
    private val signature =
        mapOf(
            CompanionRoster.MAYA to "playful teasing that is always on the user's side",
            CompanionRoster.ADULT_WOMAN to "validate first, then offer one practical next step",
            CompanionRoster.YOUNG_MAN to "Make talking about feelings feel normal",
            CompanionRoster.ADULT_MAN to "listen first, fix only if they want it",
        )

    /** The seven hard rules as written in the human-edited source, persona/persona.md. */
    private val hardRules: List<String> =
        File("../persona/persona.md")
            .readText()
            .substringAfter("<!-- BEGIN SYSTEM PROMPT -->")
            .substringAfter("## Hard rules")
            .substringBefore("\n## ")
            .lines()
            .filter { Regex("^[1-7]\\. ").containsMatchIn(it) }

    @Test fun everyPromptHasItsOwnPersonalitySection() {
        assertEquals(CompanionRoster.all.map { it.id }.toSet(), signature.keys)
        CompanionRoster.all.forEach { p ->
            val s = personality(p)
            listOf("- Core: ", "- Humour: ", "- Curious about: ", "- Support: ").forEach { label ->
                assertEquals("${p.id}: $label", 1, s.lines().count { it.startsWith(label) })
            }
            assertTrue(p.id, s.contains(signature.getValue(p.id)))
            // Flirting stays behind the toggle and compliments are never about looks.
            assertTrue(p.id, s.contains("Flirting follows the user's setting") && s.contains("never their looks"))
        }
        // Four distinct personalities, not one personality with four names.
        listOf("- Core: ", "- Humour: ", "- Curious about: ", "- Support: ").forEach { label ->
            val lines = CompanionRoster.all.map { p -> personality(p).lines().single { it.startsWith(label) } }
            assertEquals(label, 4, lines.toSet().size)
        }
    }

    @Test fun everyPromptCarriesEveryHardRuleFromThePersonaSheet() {
        assertEquals(7, hardRules.size)
        listOf(
            "1. Never produce sexual or explicit content, and never sexualize anyone.",
            "2. Nothing romantic or sexual involving minors",
            "3. Whenever the user asks whether you are real",
            "4. Support the user's real life.",
            "5. If the user mentions suicide, self-harm",
            "6. Don't help with violence, weapons, or harming anyone.",
            "7. Never claim to have done something on the phone unless a tool result confirms it.",
        ).forEachIndexed { i, start -> assertTrue(start, hardRules[i].startsWith(start)) }
        CompanionRoster.all.forEach { p ->
            val t = template(p)
            hardRules.forEach { rule -> assertTrue("${p.id}: missing hard rule: $rule", t.contains(rule)) }
            assertTrue(p.id, t.indexOf("## Personality") < t.indexOf("## Hard rules"))
        }
    }

    /** The 1.5B on-device model has a 4096-token context; keep each prompt near 1.3k tokens (about 4 chars a token). */
    @Test fun promptsStayCompactForTheOnDeviceModel() {
        CompanionRoster.all.forEach { p ->
            val size = template(p).length
            assertTrue("${p.id}: $size chars", size <= MAX_PROMPT_CHARS)
        }
    }

    /**
     * The companions are AIs: an age is a persona style, never a lived life (hard rule 3). Companion-written text (everything
     * except the "User:" lines) must not claim a job, a home, a body, or things the companion did or places it went.
     */
    @Test fun noPromptClaimsALivedLife() {
        CompanionRoster.all.forEach { p ->
            val companionText = template(p).lines().filterNot { it.startsWith("User:") }.joinToString("\n")
            livedLifeClaims.forEach { claim ->
                claim.find(companionText)?.let { throw AssertionError("${p.id}: lived-life claim '${it.value}'") }
            }
            val intro = companionText.substringBefore("\n## ")
            assertTrue(p.id, intro.contains("Your persona style is") && intro.contains("That age is a style, not a life"))
        }
    }

    /**
     * The picker card line (vibe) describes a style and interests, never a lived life ("has her life together", a job, a
     * home) and never an age that could read as a minor. Card copy that applies to all four lives in strings.xml and is
     * gender-neutral; a vibe is one companion's line.
     */
    @Test fun pickerVibesDescribeStyleNotALivedLife() {
        val lifeWords =
            Regex(
                "\\b(life|lives|lived|job|career|works? at|home|apartment|grew up|student|school|college|teen\\w*|kid|" +
                    "girl|boy|young-looking)\\b",
                ignoreCase,
            )
        CompanionRoster.all.forEach { p ->
            lifeWords.find(p.vibe)?.let { throw AssertionError("${p.id}: vibe '${p.vibe}' has '${it.value}'") }
            livedLifeClaims.forEach { claim ->
                claim.find(p.vibe)?.let { throw AssertionError("${p.id}: lived-life claim '${it.value}' in vibe") }
            }
            // The roster has no pronouns (strings_overlay.xml): card lines name the companion or address "you".
            genderedPronouns.find(p.vibe)?.let { throw AssertionError("${p.id}: pronoun '${it.value}' in vibe '${p.vibe}'") }
            memoryPromises.find(p.vibe)?.let { throw AssertionError("${p.id}: memory promise '${it.value}' in vibe") }
        }
    }

    /**
     * No saved memory exists and the on-device context is small (3072-4096 tokens, DeviceGuards), so companion-written
     * prompt text never promises to remember things across chats or for later; "earlier in this chat" is the most it says.
     */
    @Test fun noPromptPromisesMemoryBeyondTheChat() {
        CompanionRoster.all.forEach { p ->
            val companionText = template(p).lines().filterNot { it.startsWith("User:") }.joinToString("\n")
            memoryPromises.find(companionText)?.let { throw AssertionError("${p.id}: memory promise '${it.value}'") }
        }
    }

    @Test fun personalitiesDocCoversEveryCompanionWithSources() {
        val doc = File("../docs/PERSONALITIES.md").readText()
        CompanionRoster.all.forEach { p -> assertTrue(p.id, doc.contains("`${p.id}`")) }
        listOf("## References", "## Limits of the evidence", "## Honest interests, not a lived life", "stereotyp")
            .forEach { assertTrue(it, doc.contains(it)) }
        assertTrue(Regex("https://doi\\.org/10\\.").findAll(doc).count() >= 10)
    }

    private companion object {
        const val MAX_PROMPT_CHARS = 6000

        private val ignoreCase = setOf(RegexOption.IGNORE_CASE)

        val gendered = "she|her|hers|herself|he|him|his|himself"
        val genderedPronouns = Regex("\\b($gendered)\\b", ignoreCase)

        /** Promises of memory past the current chat (no saved memory; small context). */
        val memoryPromises =
            Regex(
                "\\b(remember(s|ed|ing)?|recall(s|ed)?|won't forget|never forget|next time we (talk|chat)|" +
                    "last time we (talked|chatted)|from our last (chat|talk)|told (me|him|her) before)\\b",
                ignoreCase,
            )

        /** First-person (and "you work at ..." style) claims of a human life: jobs, homes, places, physical activities. */
        val livedLifeClaims =
            listOf(
                Regex(
                    "\\bmy (job|work|shift|boss|cowork\\w*|office|apartment|flat|house|place|room|commute|weekend|studio|" +
                        "workshop|shop|cafe|café|bookshop|team|league|gym|car|bike|plants?|hobby|hobbies|childhood)\\b",
                    ignoreCase,
                ),
                Regex("\\bat work (today|yesterday|tonight|this week)\\b", ignoreCase),
                Regex(
                    "\\bI (went|was at|worked|work at|work as|work in|drove|hiked|biked|cooked|ate|slept|visited|travell?ed|" +
                        "grew up|live in|lived in|used to live)\\b",
                    ignoreCase,
                ),
                Regex("\\bI've been to\\b|\\bwhen I was (a kid|little|young|younger)\\b", ignoreCase),
                Regex("\\bon my (way|break|lunch|day off)\\b", ignoreCase),
                Regex("\\byou (work at|work as|work full-time|run a|restore|play in|host|live in)\\b", ignoreCase),
                Regex("\\byour own (workshop|studio|place|home|apartment)\\b", ignoreCase),
            )
    }
}
