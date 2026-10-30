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
     * The no-text-to-speech line stays pronoun-free in app code and resources (every locale). The old in-app copy was
     * "…so she can only reply in text".
     *
     * TODO(after #129 merges): widen the scan roots to docs/, docs/fr/ and site/ (SUPPORT-FAQ EN/FR and support.html
     * still say "she replies in text only" / "elle répond seulement par écrit" on main), and add the FAQ-quote checks:
     * docs/SUPPORT-FAQ.md's source comment quotes the current NO_TTS (it still quotes the old copy), and the FAQ,
     * site/support.html and docs/fr/SUPPORT-FAQ.md carry the pronoun-free no-TTS sentence.
     */
    @Test fun noTtsCopyIsPronounFreeEverywhere() {
        val roots = listOf("app/src/main", "voice/src/main", "core/src/main").map { File(repo, it) }
        val exts = setOf("kt", "xml")
        val files = roots.flatMap { root -> root.walkTopDown().filter { it.isFile && it.extension in exts }.toList() }
        assertTrue("no files scanned", files.size > 10)
        val old =
            Regex(
                "(?i)\\b(she|he|they) can only (reply|answer)|(she|he) replies in text" +
                    "|\\b(elle|il) (ne peut (que )?répondre|répond seulement)",
            )
        files.forEach { f -> old.find(f.readText())?.let { throw AssertionError("${f.relativeTo(repo)}: \"${it.value}\"") } }
        assertFalse(old.containsMatchIn(VoiceSettingsCopy.NO_TTS))
        assertTrue(VoiceSettingsCopy.NO_TTS.endsWith("so replies are shown as text only."))
    }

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
}
