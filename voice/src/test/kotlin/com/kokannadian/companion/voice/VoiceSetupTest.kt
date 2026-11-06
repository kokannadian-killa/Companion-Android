package com.kokannadian.companion.voice

import android.content.Intent
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** "Set up voice": confirm first, the right intents with their fallbacks, never an install, pronoun-free copy. */
class VoiceSetupTest {
    @Test fun intentsAndFallbackOrder() {
        assertEquals(
            listOf(IntentSpec("com.android.settings.TTS_SETTINGS"), IntentSpec(Settings.ACTION_SETTINGS)),
            VoiceSetup.intents(VoiceSetupTarget.SPEECH_SETTINGS),
        )
        assertEquals(
            listOf(
                IntentSpec(Intent.ACTION_VIEW, "market://details?id=com.google.android.tts"),
                IntentSpec(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=com.google.android.tts"),
            ),
            VoiceSetup.intents(VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY),
        )
    }

    @Test fun theFirstIntentThatOpensWinsAndTheFallbackIsUsedWhenItCant() {
        VoiceSetupTarget.entries.forEach { target ->
            val (primary, fallback) = VoiceSetup.intents(target)
            val tried = mutableListOf<IntentSpec>()
            assertEquals(
                primary,
                VoiceSetup.launchFirst(VoiceSetup.intents(target)) {
                    tried += it
                    true
                },
            )
            assertEquals(listOf(primary), tried)

            tried.clear()
            assertEquals(
                fallback,
                VoiceSetup.launchFirst(VoiceSetup.intents(target)) {
                    tried += it
                    it == fallback
                },
            )
            assertEquals(listOf(primary, fallback), tried)

            assertNull(VoiceSetup.launchFirst(VoiceSetup.intents(target)) { false }) // nothing could open: the UI says so
        }
    }

    @Test fun noEngineSuggestsPlayOtherwiseTheSpeechSettings() {
        assertEquals(VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY, VoiceSetup.suggested(SpeechOutputUnavailable.NO_ENGINE))
        listOf(
            SpeechOutputUnavailable.INIT_FAILED,
            SpeechOutputUnavailable.LANGUAGE_MISSING_DATA,
            SpeechOutputUnavailable.LANGUAGE_NOT_SUPPORTED,
        ).forEach { assertEquals(VoiceSetupTarget.SPEECH_SETTINGS, VoiceSetup.suggested(it)) }
    }

    @Test fun nothingOpensWithoutConfirm() {
        val prompt = VoiceSetupPrompt()
        assertNull(prompt.confirm()) // no dialog: nothing to open
        prompt.choose(VoiceSetupTarget.SPEECH_SETTINGS) // choosing alone doesn't open a dialog
        assertNull(prompt.choice.value)

        prompt.request(SpeechOutputUnavailable.NO_ENGINE) // the button: dialog only
        assertEquals(VoiceSetupTarget.SPEECH_ENGINE_ON_PLAY, prompt.choice.value)
        prompt.dismiss() // Not now
        assertNull(prompt.confirm())

        prompt.request(SpeechOutputUnavailable.NO_ENGINE)
        prompt.choose(VoiceSetupTarget.SPEECH_SETTINGS)
        assertEquals(VoiceSetupTarget.SPEECH_SETTINGS, prompt.confirm()) // Open
        assertNull(prompt.choice.value)
        assertNull(prompt.confirm()) // once per confirm
    }

    private val repo = File("..").canonicalFile

    private fun mainSources() =
        listOf("voice/src/main", "app/src/main")
            .flatMap { File(repo, it).walkTopDown().filter { f -> f.isFile && f.extension in setOf("kt", "xml") }.toList() }

    @Test fun thereIsNoInstallPath() {
        VoiceSetupTarget.entries.flatMap(VoiceSetup::intents).forEach { spec ->
            assertTrue(spec.toString(), spec.action in setOf(VoiceSetup.ACTION_TTS_SETTINGS, Settings.ACTION_SETTINGS, Intent.ACTION_VIEW))
            spec.data?.let { assertFalse(it, it.endsWith(".apk")) }
        }
        val forbidden =
            listOf(
                "REQUEST_INSTALL_PACKAGES",
                "ACTION_INSTALL_PACKAGE",
                "android.intent.action.INSTALL_PACKAGE",
                "PackageInstaller",
                "application/vnd.android.package-archive",
                "INSTALL_TTS_DATA", // the engine's own data installer; the user goes to the settings screen instead
            )
        val sources = mainSources()
        assertTrue("no sources scanned", sources.size > 20)
        sources.forEach { f ->
            val text = f.readText()
            forbidden.forEach { assertFalse("${f.relativeTo(repo)} mentions $it", text.contains(it)) }
        }
    }

    /** openVoiceSetup (the only place that starts these intents) is called once: from the dialog's Open button. */
    @Test fun intentsAreOnlyStartedFromTheConfirmButton() {
        val callers =
            mainSources().filter { it.extension == "kt" }.flatMap { f ->
                Regex("openVoiceSetup\\(").findAll(f.readText()).map { f.name }.toList()
            }
        assertEquals(listOf("SpeechUnavailableNotice.kt", "VoiceSetupIntents.kt"), callers.sorted())
        val notice = File(repo, "voice/src/main/kotlin/com/kokannadian/companion/voice/settings/SpeechUnavailableNotice.kt").readText()
        assertTrue(notice.contains("onConfirm()?.let { openFailed = !openVoiceSetup(context, it) }"))
        assertTrue(notice.contains("TextButton(onClick = { onConfirm()?.let"))
        // Nothing launches on its own (no LaunchedEffect / init path starts an activity).
        assertFalse(notice.contains("LaunchedEffect"))
    }

    @Test fun copyIsExactPronounFreeAndPg13() {
        assertEquals("Voice isn't available on this phone yet. Replies will show as text.", SpeechOutputCopy.MESSAGE)
        val pronouns = Regex("(?i)\\b(she|her|hers|herself|he|him|his|himself|they|them|their|theirs)\\b")
        val rude = Regex("(?i)\\b(damn|hell|crap|stupid|sexy)\\b")
        SpeechOutputCopy.all.forEach {
            assertFalse(it, pronouns.containsMatchIn(it))
            assertFalse(it, rude.containsMatchIn(it))
            assertTrue(it, it.isNotBlank())
        }
        assertTrue(SpeechOutputCopy.ACTION_LABEL.startsWith(SpeechOutputCopy.ACTION)) // TalkBack says the visible text first
    }
}
