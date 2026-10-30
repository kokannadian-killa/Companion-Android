package com.kokannadian.companion.app.companion

import com.kokannadian.companion.app.onboarding.BACKEND_TOKENS
import com.kokannadian.companion.app.onboarding.OnboardingPage
import com.kokannadian.companion.app.settings.LicenceNotices
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ChatBackendKind.ON_DEVICE_MODEL
import com.kokannadian.companion.chat.compliance.ChatBackendKind.PLACEHOLDER
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * docs/IN-APP-COPY-AUDIT.md rows "true only after chat-native", app side: with the model ([ON_DEVICE_MODEL], every
 * release build) the copy is unchanged; in a test build without it ([PLACEHOLDER], Echo answers) it claims no chat,
 * personality, style or model download, and the screens are wired to the build's [ChatBackendKind].
 */
class ChatNativeCopyAppGateTest {
    private val main = File("src/main/kotlin/com/kokannadian/companion/app")

    /** Claims only a model can keep: free chat, company, free wording, a style that shapes replies, a model download. */
    private val modelClaim =
        Regex("(?i)what's on your mind|keep you company|in your own words|downloaded on first use|chats with you\\.|designed to refuse")

    private fun strings(): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/values/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate {
            val e = nodes.item(it) as org.w3c.dom.Element
            e.getAttribute("name") to e.textContent.replace("\\'", "'")
        }
    }

    private fun src(path: String) = File(main, path).readText()

    @Test fun `chat greeting`() {
        assertEquals("Hi! I'm Maya. What's on your mind?", PlaceholderCopy.greeting("Maya", ON_DEVICE_MODEL))
        val test = PlaceholderCopy.greeting("Maya", PLACEHOLDER)
        assertTrue(test, test.startsWith("Hi! I'm Maya. ") && test.contains("test build"))
        assertFalse(test, modelClaim.containsMatchIn(test))
    }

    @Test fun `picker vibes`() {
        CompanionRoster.all.forEach { p ->
            assertEquals(p.vibe, PlaceholderCopy.vibe(p.vibe, ON_DEVICE_MODEL))
            val test = PlaceholderCopy.vibe(p.vibe, PLACEHOLDER)
            assertTrue(test, test.startsWith(p.vibe) && test.endsWith(PlaceholderCopy.VIBE_PLACEHOLDER_NOTE))
        }
    }

    @Test fun `onboarding hello and abilities`() {
        val hello = OnboardingPage.Hello.bodyFor("App", "Maya", ON_DEVICE_MODEL)
        assertTrue(hello, hello.startsWith(OnboardingPage.CHAT_INTRO_LINE))
        assertEquals(OnboardingPage.ASK_LINE, OnboardingPage.Abilities.bodyFor("App", "Maya", ON_DEVICE_MODEL))
        for (lang in listOf("en", "fr")) {
            val testHello = OnboardingPage.Hello.bodyFor("App", "Maya", PLACEHOLDER, lang)
            val testAsk = OnboardingPage.Abilities.bodyFor("App", "Maya", PLACEHOLDER, lang)
            assertTrue(testHello, testHello.startsWith(OnboardingPage.CHAT_INTRO_PLACEHOLDER))
            assertEquals(OnboardingPage.ASK_PLACEHOLDER, testAsk)
            listOf(testHello, testAsk).forEach { assertFalse(it, modelClaim.containsMatchIn(it)) }
            // The R5 AI notice and the reporting hint stay on the Hello page in every build.
            assertTrue(testHello.contains(OnboardingPage.AI_NOTICE))
            assertTrue(testHello.endsWith("If Maya ever says something off, long-press the message to report it."))
        }
        // A caller that forgets the backend gets the placeholder (as for the Privacy line), and no token is left.
        assertEquals(OnboardingPage.ASK_PLACEHOLDER, OnboardingPage.Abilities.bodyFor("App"))
        OnboardingPage.intro.forEach { p ->
            ChatBackendKind.entries.forEach { k ->
                val body = p.bodyFor("App", "Maya", k)
                BACKEND_TOKENS.forEach { assertFalse(body, body.contains(it)) }
            }
        }
    }

    @Test fun `licences say the chat model is not downloaded in a test build`() {
        val notices = File("src/main/assets", LicenceNotices.INDEX_ASSET).reader().use(LicenceNotices::parse)
        assertEquals(notices, LicenceNotices.forBackend(notices, ON_DEVICE_MODEL))
        val test = LicenceNotices.forBackend(notices, PLACEHOLDER)
        val models = test.filter { n -> n.covers.any { it.startsWith("model:") } }
        assertTrue("no chat-model row found", models.isNotEmpty())
        models.forEach { assertEquals(LicenceNotices.MODEL_UNUSED_PLACEHOLDER, it.usedFor) }
        test.forEach { assertFalse(it.usedFor, modelClaim.containsMatchIn(it.usedFor)) }
        // Only the "used for" text changes: every row and licence text is still listed.
        assertEquals(notices.map { it.copy(usedFor = "") }, test.map { it.copy(usedFor = "") })
    }

    @Test fun `settings style and flirting strings have honest test-build variants`() {
        val s = strings()
        listOf("companion_style_for", "companion_style_hint", "companion_flirting_subtitle").forEach { name ->
            val test = s.getValue("${name}_placeholder")
            assertFalse(test, modelClaim.containsMatchIn(test))
            assertTrue(test, test.contains("test build") || test.contains("will mean"))
        }
        assertTrue(s.getValue("companion_flirting_subtitle_placeholder").contains("PG-13"))
    }

    @Test fun `screens read the build's backend kind`() {
        val chat = src("chat/ChatScreen.kt")
        assertTrue(chat.contains("PlaceholderCopy.greeting(name, ChatBuild.backendKind)"))
        assertFalse(chat.contains("What's on your mind?"))
        val picker = src("companion/CompanionPicker.kt")
        assertTrue(picker.contains("backend: ChatBackendKind = ChatBuild.backendKind"))
        assertTrue(picker.contains("PlaceholderCopy.vibe(profile.vibe, backend)"))
        assertFalse("the card shows the gated vibe", picker.contains("profile.vibe,\n"))
        val section = src("settings/CompanionSection.kt")
        assertTrue(section.contains("backend: ChatBackendKind = ChatBuild.backendKind"))
        listOf("companion_style_for", "companion_style_hint", "companion_flirting_subtitle").forEach {
            assertTrue(it, section.contains("R.string.${it}_placeholder else R.string.$it"))
        }
        assertTrue(src("onboarding/OnboardingScreen.kt").contains("onSelectCompanion, backend = chatBackend)"))
        val licences = src("settings/LicencesScreen.kt")
        assertTrue(licences.contains("LicenceNotices.forBackend(load(LicenceNotices.INDEX_ASSET), ChatBuild.backendKind)"))
        assertTrue(src("safety/SafetyScreens.kt").contains("SafetyProtocol.sectionsFor(ChatBuild.backendKind)"))
    }
}
