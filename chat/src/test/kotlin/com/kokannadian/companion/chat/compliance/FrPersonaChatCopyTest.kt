package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.EchoLlmBackend
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

/**
 * French persona/chat review (feature/fr-persona-pass): in-app scripted French addresses the user
 * as informal tu for every companion, and does not leak English. There are no per-companion French
 * persona templates on this tree; the shared settings line, included only on a French display locale,
 * keeps model French on the same register and must not appear in an English prompt.
 */
class FrPersonaChatCopyTest {
    private val vous = Regex("""(?i)\b(vous|votre|vos|vôtre|vôtres)\b""")

    // Obvious English leftovers in a French line. Official product names on the crisis card are
    // allow-listed (HOME, Crisis Text Line, Find A Helpline, Samaritans, URLs).
    private val englishLeak =
        Regex(
            """(?i)\b(placeholder|settings|please|welcome|click|loading|failed|reminder|reminders|""" +
                """allow|cancel|delete|skip|okay|hello)\b""",
        )
    private val officialEnglish =
        Regex(
            """(?i)(Crisis Text Line|Find A Helpline|Samaritans|988lifeline\.org|""" +
                """findahelpline\.com|HOME)""",
        )

    private fun scriptedFrenchLines(): List<Pair<String, String>> =
        listOf(
            "HONEST_ANSWER_FR" to AiHonesty.HONEST_ANSWER_FR,
            "PLACEHOLDER_HONEST_ANSWER_FR" to AiHonesty.PLACEHOLDER_HONEST_ANSWER_FR,
            "PLACEHOLDER_NOTICE_FR" to ComplianceCopy.PLACEHOLDER_NOTICE_FR,
            "CRISIS_LINE_FR" to ComplianceCopy.CRISIS_LINE_FR,
            "CRISIS_LINE_REPEAT_FR" to ComplianceCopy.CRISIS_LINE_REPEAT_FR,
        ) + crisisAndHeldStrings()

    private fun crisisAndHeldStrings(): List<Pair<String, String>> {
        val root = repoRoot()
        val files =
            listOf(
                File(root, "app/src/main/res/values-fr/strings_crisis.xml"),
                File(root, "app/src/main/res/values-fr/strings.xml"),
            )
        val out = mutableListOf<Pair<String, String>>()
        val stringRe = Regex("""<string name="([^"]+)">([\s\S]*?)</string>""")
        files.forEach { f ->
            stringRe.findAll(f.readText()).forEach { m ->
                val text =
                    m.groupValues[2]
                        .replace("\\'", "'")
                        .replace("""\u00A0""", "\u00A0")
                        .replace("\\u00A0", "\u00A0")
                out += m.groupValues[1] to text
            }
        }
        return out
    }

    private fun repoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            if (File(dir, "app/src/main/res/values-fr/strings_crisis.xml").isFile) return dir
            dir = dir.parentFile
        }
        error("repo root not found from user.dir")
    }

    private fun withoutOfficialNames(text: String): String = officialEnglish.replace(text, " ")

    @Test
    fun `every companion gets the shared tu register instruction and stays under the template cap`() {
        CompanionRoster.all.forEach { p ->
            val settings = PersonaPrompt.settingsSection(deviceLanguage = "fr")
            assertTrue(p.id, settings.contains(PersonaPrompt.FRENCH_ADDRESS_TU))
            assertTrue(p.id, PersonaPrompt.FRENCH_ADDRESS_TU.contains("address them as tu"))
            assertTrue(p.id, PersonaPrompt.FRENCH_ADDRESS_TU.contains("never vous"))
            val template = File(repoRoot(), "chat/src/main/assets/${p.personaPrompt}").readText()
            assertTrue("${p.id}: ${template.length} chars", template.length <= 6000)
        }
    }

    @Test
    fun `english locale keeps the french instruction out of the prompt and the honesty path in English`() =
        runTest {
            CompanionRoster.all.forEach { p ->
                val template = File(repoRoot(), "chat/src/main/assets/${p.personaPrompt}").readText()
                val englishPrompts =
                    listOf(
                        PersonaPrompt.compose(template, p.defaultName, p.defaultName, deviceLanguage = "en"),
                        PersonaPrompt.compose(template, p.defaultName, p.defaultName, deviceLanguage = "en-US"),
                        PersonaPrompt.settingsSection(),
                        PersonaPrompt.settingsSection(deviceLanguage = "de"),
                    )
                englishPrompts.forEach { prompt ->
                    assertFalse("${p.id}: $prompt", prompt.contains(PersonaPrompt.FRENCH_ADDRESS_TU))
                    assertFalse("${p.id}: $prompt", prompt.contains("reply in French"))
                }
                for (tag in listOf("fr", "fr-CA", "FR_ca")) {
                    assertTrue(
                        tag,
                        PersonaPrompt.settingsSection(deviceLanguage = tag).contains(PersonaPrompt.FRENCH_ADDRESS_TU),
                    )
                }
            }
            val c =
                ChatController(
                    tools = ToolRegistry(emptyList(), clock = { 0L }),
                    backend = EchoLlmBackend(),
                    safety = KeywordReplySafety(),
                    parser = IntentParser { LocalDateTime.of(2026, 11, 17, 10, 0) },
                    systemPrompt = PersonaPrompt.settingsSection(deviceLanguage = "en"),
                    streamChunkDelayMs = 0,
                    reactionMs = 0,
                    crisisSecondCheck = CrisisSecondCheck { false },
                    deviceLanguage = { "en" },
                )
            // Echo/placeholder backend: English ask must get the English placeholder, never the French one.
            val reply = c.send("Are you a real person?")
            assertEquals(AiHonesty.PLACEHOLDER_HONEST_ANSWER, reply)
            assertFalse(reply, reply.contains("Je suis"))
        }

    @Test
    fun `scripted French chat and safety lines use tu and do not mix vous for any companion`() {
        val lines = scriptedFrenchLines()
        assertTrue("expected crisis/held plus honesty/crisis lines", lines.size >= 8)
        CompanionRoster.all.forEach { p ->
            lines.forEach { (name, text) ->
                assertFalse("${p.id} $name uses vous: $text", vous.containsMatchIn(text))
            }
        }
        // Lines that address the user use tu-forms (the card title and some labels have no 2nd person).
        val addressing =
            lines.filter { (name, _) ->
                name in
                    setOf(
                        "HONEST_ANSWER_FR",
                        "PLACEHOLDER_NOTICE_FR",
                        "CRISIS_LINE_FR",
                        "CRISIS_LINE_REPEAT_FR",
                        "crisis_headline_other",
                        "crisis_note_911",
                        "crisis_note_local",
                    )
            }
        addressing.forEach { (name, text) ->
            val tu = Regex("""(?i)\b(tu|toi|ton|ta|tes|te|t'|t’)\b""").containsMatchIn(text)
            assertTrue("$name should address the user as tu: $text", tu)
        }
    }

    @Test
    fun `scripted French chat and safety lines do not leak English`() {
        CompanionRoster.all.forEach { p ->
            scriptedFrenchLines().forEach { (name, text) ->
                val rest = withoutOfficialNames(text)
                englishLeak.find(rest)?.let {
                    throw AssertionError("${p.id} $name English leak '${it.value}': $text")
                }
                assertFalse("${p.id} $name still has calque: $text", text.contains("espace réservé"))
            }
        }
    }

    @Test
    fun `reviewed wording is pinned`() {
        assertEquals(
            "Version de test : tu ne discutes pas avec une personne, et les réponses du chat sont un texte de remplacement, pas une IA.",
            ComplianceCopy.PLACEHOLDER_NOTICE_FR,
        )
        assertEquals(
            "Je ne suis pas un être humain. C'est une version de test : les réponses du chat sont un texte de remplacement, pas une IA.",
            AiHonesty.PLACEHOLDER_HONEST_ANSWER_FR,
        )
        val crisisLineFr =
            "Je sors un instant de notre échange. " +
                "Je suis une IA, alors je ne peux pas t'aider en situation de crise comme le ferait une personne, " +
                "mais tu mérites du soutien maintenant, et les personnes de ces lignes gratuites peuvent te parler. " +
                "Je suis toujours là pour parler aussi."
        assertEquals(crisisLineFr, ComplianceCopy.CRISIS_LINE_FR)
        assertFalse(ComplianceCopy.CRISIS_LINE_FR.contains("petite pause"))
        assertEquals(
            "Je suis une IA qui fonctionne sur ton téléphone, pas un être humain. Ça me fait toujours plaisir de discuter avec toi.",
            AiHonesty.HONEST_ANSWER_FR,
        )
    }
}
