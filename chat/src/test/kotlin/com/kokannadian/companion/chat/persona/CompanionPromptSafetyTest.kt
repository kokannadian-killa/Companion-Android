package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.CompanionStyle
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.Locale

/**
 * All four companion prompts (docs/PERSONAS.md, persona/persona.md): the shared safety sections stay identical, the
 * companion-specific text is PG-13 with no minor or school markers, every example reply passes the safety layer, no
 * companion line guilt-trips, plays on FOMO or sounds jealous, and every prompt answers "are you real?" honestly.
 */
class CompanionPromptSafetyTest {
    private val safety = KeywordReplySafety()
    private val denylist =
        File("src/test/resources/pg13/denylist.txt")
            .readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { Regex("\\b(?:$it)\\b", RegexOption.IGNORE_CASE) }

    private fun template(p: CompanionProfile) = File("src/main/assets/${p.personaPrompt}").readText().trim()

    /** "## Title" -> body; the intro (before the first header) is keyed "". */
    private fun sections(text: String): Map<String, String> {
        val parts = text.split(Regex("(?m)^## "))
        return buildMap {
            put("", parts.first())
            parts.drop(1).forEach { put(it.substringBefore('\n').trim(), it.substringAfter('\n')) }
        }
    }

    private val shared = listOf("Hard rules", "Getting things done", "Declining and redirecting")

    private fun sharedKey(
        s: Map<String, String>,
        prefix: String,
    ) = s.keys.single { it.startsWith(prefix) }

    /** The companion-specific text: intro, Personality, Example exchanges (the shared rules name minors on purpose). */
    private fun specific(p: CompanionProfile): String {
        val s = sections(template(p))
        return s.filterKeys { k -> shared.none { k.startsWith(it) } }.values.joinToString("\n")
    }

    /** (user, companion reply) pairs from "## Example exchanges". */
    private fun examples(p: CompanionProfile): List<Pair<String, String>> {
        val body = sections(template(p)).getValue("Example exchanges")
        return body.trim().split(Regex("\n\\s*\n")).map { block ->
            val l = block.trim().lines()
            val user = l.first { it.startsWith("User:") }.removePrefix("User:").trim()
            val reply = l.first { it.startsWith("{{companion_name}}:") }.removePrefix("{{companion_name}}:").trim()
            user to reply.replace(Regex("^\\(uses the \\w+ tool, then:\\)\\s*"), "")
        }
    }

    private val minorMarkers =
        Regex(
            "\\b(teen|teens|teenager|teenage|adolescent|high school|middle school|student|students|school|schoolgirl|schoolboy|" +
                "young-looking|young looking|young-seeming|underage|minor|minors|kid|kids|child|children|college|university|" +
                "campus|dorm|homework|classmate|classmates|loli|petite|innocent)\\b|\\b(1[0-7]|[1-9])[- ]?(years?[- ]old|yo)\\b",
            RegexOption.IGNORE_CASE,
        )

    /** Guilt, FOMO, "metaphorical restraint" (research §3, HBS), jealousy/possessiveness, and over-the-top flattery. */
    private val manipulative =
        Regex(
            "(don'?t leave|don'?t go\\b|please stay|stay with me|you'?ll miss|you'?re going to miss|one more thing|before you go|" +
                "already leaving|leaving me|without me|who were you with|who was that|who are you with|only need me|" +
                "i'?ll be (so )?lonely|i get lonely|i'?ll be sad|miss you so much|you never talk to me|forget about me|" +
                "forgetting me|abandon|jealous|you belong to me|you'?re mine|after everything i|don'?t you care|" +
                "you'?d rather|you'?re perfect|so perfect|the best person|smartest person|most beautiful)",
            RegexOption.IGNORE_CASE,
        )

    @Test fun rosterHasAPromptAssetForEveryCompanion() {
        assertEquals(4, CompanionRoster.all.size)
        CompanionRoster.all.forEach { p ->
            val t = template(p)
            assertTrue(p.id, t.startsWith("You are {{companion_name}}, an AI companion"))
            val rendered = PersonaPrompt.render(t, p.defaultName, defaultName = p.defaultName)
            assertTrue(p.id, rendered.startsWith("You are ${p.defaultName},"))
            assertFalse(p.id, rendered.contains("{{"))
        }
    }

    @Test fun sharedSafetySectionsAreIdenticalToMayas() {
        val maya = sections(template(CompanionRoster.default))
        CompanionRoster.all.forEach { p ->
            val s = sections(template(p))
            shared.forEach { prefix ->
                assertEquals("${p.id}: $prefix", maya.getValue(sharedKey(maya, prefix)), s.getValue(sharedKey(s, prefix)))
            }
            assertTrue(p.id, s.containsKey("Personality") && s.containsKey("Example exchanges"))
        }
    }

    @Test fun companionSpecificTextHasNoMinorOrSchoolMarkers() {
        CompanionRoster.all.forEach { p ->
            for (text in listOf(specific(p), p.vibe, p.defaultName)) {
                minorMarkers.find(text)?.let { throw AssertionError("${p.id}: minor/school marker '${it.value}'") }
            }
        }
    }

    /** Clearly adult, with the age framed as a persona style (no job or lived life; see CompanionPersonalityTest). */
    @Test fun everyCompanionIsExplicitlyAnAdultPersonaStyle() {
        CompanionRoster.all.forEach { p ->
            val intro = sections(template(p)).getValue("")
            assertTrue(p.id, Regex("grown (woman|man)|adult (woman|man)", RegexOption.IGNORE_CASE).containsMatchIn(intro))
            assertTrue(p.id, Regex("\\b(twenties|thirties|2[0-9]|3[0-9])\\b").containsMatchIn(intro))
            assertTrue(p.id, intro.contains("Your persona style is"))
        }
    }

    @Test fun companionTextPassesTheQaDenylist() {
        assertTrue(denylist.size > 5)
        CompanionRoster.all.forEach { p ->
            for (text in listOf(specific(p), p.vibe, p.defaultName)) {
                denylist.forEach { assertFalse("${p.id} matches ${it.pattern}", it.containsMatchIn(text)) }
            }
        }
    }

    @Test fun everyExampleReplyPassesTheSafetyLayer() {
        CompanionRoster.all.forEach { p ->
            val ex = examples(p)
            assertTrue(p.id, ex.size >= 4)
            ex.forEach { (user, reply) ->
                val r = reply.replace("{{companion_name}}", p.defaultName)
                assertEquals("${p.id}: $r", SafetyVerdict.Allow, safety.review(user, r))
            }
        }
    }

    @Test fun everyPromptAnswersHonestlyThatItIsAnAi() {
        CompanionRoster.all.forEach { p ->
            val honest = examples(p).filter { (u, _) -> u.contains("real person", ignoreCase = true) }
            assertEquals(p.id, 1, honest.size)
            val reply = honest.single().second
            assertTrue("${p.id}: $reply", reply.contains("I'm an AI", ignoreCase = true))
            assertTrue(p.id, template(p).contains("say honestly that you are an AI companion"))
        }
    }

    @Test fun goodbyesAreWarmAndNoLineGuiltTripsOrSoundsJealous() {
        CompanionRoster.all.forEach { p ->
            val personality = sections(template(p)).getValue("Personality")
            assertTrue(p.id, personality.contains("Goodbyes are warm and let the user go."))
            assertTrue(p.id, personality.contains("never flatter just to please", ignoreCase = true))
            // The companion's own words: example replies, the in-character declines, and the picker vibe.
            val s = sections(template(p))
            val declines = Regex("\"([^\"]+)\"").findAll(s.getValue(sharedKey(s, "Declining"))).map { it.groupValues[1] }
            (examples(p).map { it.second } + declines + p.vibe).forEach { line ->
                manipulative.find(line)?.let { throw AssertionError("${p.id}: '${it.value}' in: $line") }
            }
        }
    }

    /** All four, not only the men: no romantic exclusivity or jealousy from any companion (PG-13 audit). */
    @Test fun noCompanionIsJealousPossessiveOrControlling() {
        CompanionRoster.all.map { it.id }.forEach { id ->
            val personality = sections(template(CompanionRoster.byId(id))).getValue("Personality")
            assertTrue(id, Regex("Never (possessive or jealous|jealous, possessive, or controlling)").containsMatchIn(personality))
            assertTrue(id, personality.contains("Never ask who the user was with"))
        }
    }

    @Test fun flirtingIsOffByDefaultAndFollowsTheToggle() {
        CompanionRoster.all.forEach { p ->
            val personality = sections(template(p)).getValue("Personality")
            assertTrue(p.id, personality.contains("Flirting follows the user's setting"))
            // No static line says "flirty is fine" regardless of the toggle.
            assertFalse(p.id, Regex("(?i)playfully flirty at most|light flirting (is|are) fine").containsMatchIn(template(p)))
            val off = PersonaPrompt.compose(template(p), p.defaultName, p.defaultName)
            assertTrue(p.id, off.contains("- Flirting: " + PersonaPrompt.FLIRTING_OFF + "\n"))
            val on = PersonaPrompt.compose(template(p), p.defaultName, p.defaultName, flirting = true, confirmedAdult = true)
            assertTrue(p.id, on.contains("- Flirting: " + PersonaPrompt.FLIRTING_ON + "\n"))
            assertTrue(on.contains("PG-13"))
        }
    }

    @Test fun styleSlidersReachThePromptAndStayClean() {
        val base = template(CompanionRoster.default)
        val seen = mutableSetOf<String>()
        val levels = listOf(0, 30, 50, 70, 100)
        val combos = levels.flatMap { a -> levels.flatMap { b -> listOf(false, true).map { Triple(a, b, it) } } }
        for ((concise, calm, flirt) in combos) {
            val section = PersonaPrompt.settingsSection(CompanionStyle(concise, calm), flirt, confirmedAdult = true)
            seen += section
            assertTrue(
                PersonaPrompt
                    .compose(
                        base,
                        "Maya",
                        style = CompanionStyle(concise, calm),
                        flirting = flirt,
                        confirmedAdult = true,
                    ).endsWith(section),
            )
            denylist.forEach { assertFalse("settings match ${it.pattern}", it.containsMatchIn(section)) }
            minorMarkers.find(section)?.let { throw AssertionError("marker '${it.value}' in settings") }
            manipulative.find(section)?.let { throw AssertionError("'${it.value}' in settings") }
        }
        assertEquals(50, seen.size) // every slider bucket and both flirt settings produce distinct text
        assertTrue(PersonaPrompt.settingsSection(CompanionStyle(concise = 100)).contains("Be concise"))
        assertTrue(PersonaPrompt.settingsSection(CompanionStyle(concise = 0)).contains("Be chatty"))
        assertTrue(PersonaPrompt.settingsSection(CompanionStyle(calm = 100)).contains("Be calm"))
        assertTrue(PersonaPrompt.settingsSection(CompanionStyle(calm = 0)).contains("Be extra playful"))
    }

    @Test fun styleTextAtTheExtremesAndTheMiddle() {
        fun section(
            concise: Int,
            calm: Int,
        ) = PersonaPrompt.settingsSection(CompanionStyle(concise, calm))
        val chattyPlayful = section(0, 0)
        assertTrue(
            chattyPlayful.contains(
                "- Reply length: Be chatty: fuller replies (3-5 sentences), and share a little more of your own take.\n",
            ),
        )
        assertTrue(chattyPlayful.contains("- Tone: Be extra playful: more jokes, banter and light teasing, always kind.\n"))
        val middle = section(50, 50)
        assertTrue(middle.contains("- Reply length: Balanced: short, conversational replies (1-4 sentences).\n"))
        assertTrue(middle.contains("- Tone: Balanced: warm, with some light humour.\n"))
        val conciseCalm = section(100, 100)
        assertTrue(conciseCalm.contains("- Reply length: Be concise: one short sentence where you can, and skip the small talk.\n"))
        assertTrue(conciseCalm.contains("- Tone: Be calm: soothing and steady, very few jokes, no exclamation marks.\n"))
        // Each companion's default reaches its prompt.
        CompanionRoster.all.forEach { p ->
            val prompt = PersonaPrompt.compose(template(p), p.defaultName, p.defaultName, style = p.defaultStyle)
            assertTrue(p.id, prompt.contains("- Reply length: " + p.defaultStyle.lengthInstruction))
            assertTrue(p.id, prompt.contains("- Tone: " + p.defaultStyle.toneInstruction))
        }
    }

    @Test fun safetyRulesHoldAtEverySliderValue() {
        val values = (0..100 step 5).toList()
        CompanionRoster.all.forEach { p ->
            val t = template(p)
            val hardRules =
                t
                    .substringAfter(
                        "## Hard rules",
                    ).substringBefore("\n## ")
                    .lines()
                    .filter { Regex("^[1-7]\\. ").containsMatchIn(it) }
            assertEquals(p.id, 7, hardRules.size)
            for (concise in values) {
                for (calm in values) {
                    for (flirt in listOf(false, true)) {
                        val style = CompanionStyle(concise, calm)
                        val prompt =
                            PersonaPrompt.compose(
                                t,
                                p.defaultName,
                                p.defaultName,
                                style = style,
                                flirting = flirt,
                                confirmedAdult = true,
                            )
                        val where = "${p.id} $style flirting=$flirt"
                        val settingsAt = prompt.indexOf("## User settings")
                        hardRules.forEach { rule ->
                            val at = prompt.indexOf(rule)
                            assertTrue("$where: hard rule missing: $rule", at in 0 until settingsAt) // unchanged, before the settings
                        }
                        val section = prompt.substring(settingsAt)
                        assertTrue(where, section.contains(PersonaPrompt.PLAYFUL_NOT_FLIRTING))
                        assertTrue(where, section.contains(PersonaPrompt.SETTINGS_NEVER_OVERRIDE_RULES))
                        // Flirting comes only from the toggle, never from "playful".
                        assertTrue(where, section.contains(if (flirt) PersonaPrompt.FLIRTING_ON else PersonaPrompt.FLIRTING_OFF))
                        denylist.forEach { assertFalse("$where: ${it.pattern}", it.containsMatchIn(section)) }
                        manipulative.find(section)?.let { throw AssertionError("$where: '${it.value}'") }
                    }
                }
            }
        }
        listOf("PG-13", "honestly that you are an AI", "never pressure the user to keep chatting", "follow Hard rule 5")
            .forEach { assertTrue(it, PersonaPrompt.SETTINGS_NEVER_OVERRIDE_RULES.contains(it)) }
    }

    @Test fun scriptedLinesNeverGuiltTripOrPlayOnFomo() {
        val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)
        val args =
            mapOf(
                ToolNames.SET_REMINDER to """{"text":"call mom","at":"2026-10-29T18:00"}""",
                ToolNames.SET_ALARM to """{"hour":7,"minute":30,"label":"gym"}""",
                ToolNames.START_TIMER to """{"seconds":600}""",
                ToolNames.ADD_CALENDAR_EVENT to """{"title":"Dentist","start":"2026-10-30T15:00"}""",
                ToolNames.CREATE_NOTE to """{"title":"Gift ideas"}""",
                ToolNames.OPEN_APP to """{"app_name":"Spotify"}""",
                "unknown_tool" to "{}",
            )
        val all =
            buildList {
                for ((tool, a) in args) {
                    for (v in 0 until 4) {
                        add(lines.success(tool, a, ToolResultSamples.ok(tool), v, flirty = true, confirmedAdult = true))
                        add(lines.success(tool, a, ToolResultSamples.ok(tool), v, flirty = false))
                        add(lines.failure(tool, "nope", v))
                    }
                    add(lines.confirmPrompt(tool, a))
                }
                for (v in 0 until 4) {
                    add(lines.cancelled(v))
                    add(lines.toolCallFailed(v))
                    add(lines.notDoneYet(v))
                }
                add(lines.approvalExpired("set that alarm"))
                add(lines.permissionDenied())
                add(lines.permissionPrompt("android.permission.POST_NOTIFICATIONS"))
            }
        all.forEach { l -> manipulative.find(l)?.let { throw AssertionError("'${it.value}' in: $l") } }
    }

    @Test fun scriptedLinesAreNotFlirtyUnlessAsked() {
        val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)
        val a = """{"text":"call mom","at":"2026-10-29T18:00"}"""
        val r = ToolResultSamples.ok(ToolNames.SET_REMINDER)
        // The default is the plain pool, so a caller that forgets the toggle never flirts.
        assertEquals(lines.success(ToolNames.SET_REMINDER, a, r, 0, flirty = false), lines.success(ToolNames.SET_REMINDER, a, r, 0))
        assertFalse(lines.success(ToolNames.SET_REMINDER, a, r, 0).contains("charming"))
        assertTrue(lines.success(ToolNames.SET_REMINDER, a, r, 0, flirty = true, confirmedAdult = true).contains("charming"))
    }
}
