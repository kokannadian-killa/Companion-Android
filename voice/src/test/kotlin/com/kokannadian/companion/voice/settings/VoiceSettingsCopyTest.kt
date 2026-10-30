package com.kokannadian.companion.voice.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Voice settings copy matches the real mic flows (IN-APP-COPY-AUDIT.md, #100) and never genders the companion. */
class VoiceSettingsCopyTest {
    private val repo = File("..").canonicalFile
    private val settingsDir = File(repo, "voice/src/main/kotlin/com/kokannadian/companion/voice/settings")

    private fun read(path: String) = File(repo, path).readText()

    /** Every string literal in the voice settings UI files. */
    private val literals: List<String> by lazy {
        settingsDir
            .listFiles { f -> f.extension == "kt" }!!
            .flatMap { f -> Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(f.readText()).map { it.groupValues[1] }.toList() }
    }

    @Test fun newCopyIsExact() {
        assertEquals("This phone has no text-to-speech engine, so replies are shown as text only.", VoiceSettingsCopy.NO_TTS)
        assertEquals("Read chat replies aloud.", VoiceSettingsCopy.SPEAK_REPLIES_SUMMARY)
        assertEquals(
            "In chat, tap Mic to talk instead of typing, then tap Done when you've finished. " +
                "On the push-to-talk screen (long-press your companion on the home screen), hold the button while you talk " +
                "and let go to send. The mic is only on while it's listening, " +
                "speech is turned into text on your phone unless you allow online recognition below, " +
                "and we never record or upload your voice.",
            VoiceSettingsCopy.MIC_INTRO,
        )
    }

    @Test fun sectionUsesTheCopy() {
        val section = File(settingsDir, "VoiceSettingsSection.kt").readText()
        listOf("VoiceSettingsCopy.NO_TTS", "VoiceSettingsCopy.SPEAK_REPLIES_SUMMARY", "VoiceSettingsCopy.MIC_INTRO")
            .forEach { assertTrue(it, section.contains(it)) }
    }

    @Test fun noHoldTheMicAndNoGenderedPronounInVoiceSettingsCopy() {
        val all = literals + listOf(VoiceSettingsCopy.NO_TTS, VoiceSettingsCopy.SPEAK_REPLIES_SUMMARY, VoiceSettingsCopy.MIC_INTRO)
        all.forEach { s ->
            assertFalse(s, s.contains("Hold the mic", ignoreCase = true))
            assertFalse(s, Regex("(?i)\\b(her|hers|herself|she|he|him|his)\\b").containsMatchIn(s))
        }
    }

    /**
     * The no-text-to-speech line stays pronoun-free in app code and resources (every locale), the docs (EN and
     * docs/fr/) and the site. The old in-app copy was "…so she can only reply in text".
     *
     * [KNOWN_LEFTOVERS] lists the old wording that Store's docs still carry; it is skipped here, and
     * [knownLeftoversAreStillThere] fails once it is fixed, so the entry gets removed.
     */
    @Test fun noTtsCopyIsPronounFreeEverywhere() {
        val code = listOf("app/src/main", "voice/src/main", "core/src/main").flatMap { scan(it, setOf("kt", "xml")) }
        val docs = scan("docs", setOf("md", "html", "txt")) + scan("site", setOf("html", "md", "txt"))
        assertTrue("no code scanned", code.size > 10)
        assertTrue("no docs/fr scanned", docs.any { it.relativeTo(repo).path.startsWith("docs/fr/") })
        assertTrue("no site scanned", docs.any { it.relativeTo(repo).path.startsWith("site/") })
        (code + docs).forEach { f ->
            val rel = f.relativeTo(repo).path
            val text = KNOWN_LEFTOVERS[rel].orEmpty().fold(f.readText()) { t, leftover -> t.replace(leftover, "") }
            OLD_NO_TTS.find(text)?.let { throw AssertionError("$rel: \"${it.value}\"") }
        }
        assertFalse(OLD_NO_TTS.containsMatchIn(VoiceSettingsCopy.NO_TTS))
        assertTrue(VoiceSettingsCopy.NO_TTS.endsWith("so replies are shown as text only."))
    }

    /** The FAQ (EN, FR) and site/support.html carry the pronoun-free no-TTS sentence (#129's wording). */
    @Test fun faqAndSiteCarryThePronounFreeNoTtsSentence() {
        val en = "If your phone has no text-to-speech engine, your companion replies in text only."
        assertTrue(read("docs/SUPPORT-FAQ.md").contains(en))
        assertTrue(read("site/support.html").contains(en))
        assertTrue(
            read("docs/fr/SUPPORT-FAQ.md")
                .contains("Si votre cellulaire n'a aucun moteur de synthèse vocale, votre compagnon répond seulement par écrit."),
        )
    }

    /** The FAQ's source comment quotes the in-app no-TTS line, either the current one or the known leftover. */
    @Test fun faqSourceCommentQuotesTheNoTtsLine() {
        val faq = read("docs/SUPPORT-FAQ.md")
        val pending = KNOWN_LEFTOVERS["docs/SUPPORT-FAQ.md"].orEmpty()
        assertTrue(faq.contains(VoiceSettingsCopy.NO_TTS) || pending.any { faq.contains(it) })
    }

    @Test fun knownLeftoversAreStillThere() {
        KNOWN_LEFTOVERS.forEach { (path, leftovers) ->
            leftovers.forEach { assertTrue("$path no longer has \"$it\": remove it from KNOWN_LEFTOVERS", read(path).contains(it)) }
        }
    }

    private fun scan(
        path: String,
        exts: Set<String>,
    ): List<File> =
        File(repo, path)
            .walkTopDown()
            .onEnter { it.name != "build" && !it.name.startsWith(".") }
            .filter { it.isFile && it.extension in exts }
            .toList()

    @Test fun micCopyMatchesTheRealFlows() {
        // Chat: the MicButton reads "Mic", and "Done" while listening (tap / tap).
        val chat = read("app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt")
        assertTrue(chat.contains("if (mic == MicState.LISTENING) \"Done\" else \"Mic\""))
        assertTrue(VoiceSettingsCopy.MIC_INTRO.contains("tap Mic"))
        assertTrue(VoiceSettingsCopy.MIC_INTRO.contains("tap Done"))
        // Home-screen push-to-talk: hold the button, let go to send.
        val ptt = read("app/src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkSession.kt")
        assertTrue(ptt.contains("HOLD_TO_TALK = \"Hold to talk\""))
        assertTrue(ptt.contains("let go when you're done"))
        assertTrue(VoiceSettingsCopy.MIC_INTRO.contains("hold the button while you talk and let go to send"))
    }

    private companion object {
        val OLD_NO_TTS =
            Regex(
                "(?i)\\b(she|he|they) can only (reply|answer)|(she|he) replies in text" +
                    "|\\b(elle|il) (ne peut (que )?répondre|répond seulement)",
            )

        /**
         * Old no-TTS wording still in Store-owned docs, skipped by [noTtsCopyIsPronounFreeEverywhere]. Not ours to edit:
         * docs/SUPPORT-FAQ.md's Sources comment (voice section) still quotes the pre-#100 in-app line.
         */
        val KNOWN_LEFTOVERS =
            mapOf(
                "docs/SUPPORT-FAQ.md" to listOf("This phone has no text-to-speech engine, so she can only reply in text."),
            )
    }
}
