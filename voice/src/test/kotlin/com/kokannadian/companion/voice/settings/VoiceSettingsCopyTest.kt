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
