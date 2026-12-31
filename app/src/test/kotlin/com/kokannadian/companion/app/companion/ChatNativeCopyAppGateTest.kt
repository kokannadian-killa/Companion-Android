package com.kokannadian.companion.app.companion

import com.kokannadian.companion.app.onboarding.BACKEND_TOKENS
import com.kokannadian.companion.app.onboarding.OnboardingPage
import com.kokannadian.companion.app.settings.LicenceNotices
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ChatBackendKind.ON_DEVICE_MODEL
import com.kokannadian.companion.chat.compliance.ChatBackendKind.PLACEHOLDER
import com.kokannadian.companion.chat.compliance.SafetyProtocol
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
        Regex(
            "(?i)what's on your mind|keep you company|in your own words|downloaded on first use|chats with you\\.|designed to refuse|" +
                "before the companion replies|every reply is also checked|companion stays supportive",
        )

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

    @Test fun `Settings Safety renders the gated protocol in both kinds of build`() {
        // Only the gated list reaches the screen; the ungated SafetyProtocol.sections stays for docs/site sync.
        main.walkTopDown().filter { it.extension == "kt" }.forEach {
            assertFalse(it.path, Regex("SafetyProtocol\\.sections\\b").containsMatchIn(it.readText()))
        }
        val release = SafetyProtocol.sectionsFor(ON_DEVICE_MODEL).joinToString(" ") { it.body }
        assertEquals(SafetyProtocol.sections.joinToString(" ") { it.body }, release)
        assertTrue(release.contains("before the companion replies") && release.contains("every reply is also checked"))
        val test = SafetyProtocol.sectionsFor(PLACEHOLDER).joinToString(" ") { it.body }
        assertFalse(test, modelClaim.containsMatchIn(test))
        assertTrue(test, test.contains("This test build's chat replies are a fixed placeholder, not AI."))
    }

    @Test fun `Safety and reports intro in both kinds of build`() {
        val s = strings()
        assertEquals(
            "%1\$s checks every reply before you see it and keeps things friendly and PG-13. If something still slips through, " +
                "long-press the message (or tap ⋮) to report it.",
            s.getValue("report_safety_intro"),
        )
        val test = s.getValue("report_safety_intro_placeholder")
        assertTrue(test, test.startsWith("%1\$s's chat replies in this test build are a fixed placeholder, not AI."))
        assertFalse(test, Regex("(?i)every reply|friendly").containsMatchIn(test))
        assertTrue(test, test.contains("long-press the message (or tap ⋮) to report it."))
        val ui = src("report/ReportUi.kt")
        assertTrue(ui.contains("backend: ChatBackendKind = ChatBuild.backendKind"))
        assertTrue(ui.contains("if (backend == ChatBackendKind.PLACEHOLDER) R.string.report_safety_intro_placeholder else"))
        assertTrue(ui.contains("Text(stringResource(intro, companionName)"))
    }

    @Test fun `screens read the build's backend kind`() {
        val chat = src("chat/ChatScreen.kt")
        assertTrue(chat.contains("PlaceholderCopy.greeting(name, ChatBuild.backendKind)"))
        assertFalse(chat.contains("What's on your mind?"))
        val picker = src("companion/CompanionPicker.kt")
        assertTrue(picker.contains("backend: ChatBackendKind = ChatBuild.backendKind"))
        assertTrue(picker.contains("PlaceholderCopy.vibe(companionVibe(profile), backend)"))
        assertFalse("the card shows the gated vibe", picker.contains("profile.vibe,\n"))
        val section = src("settings/CompanionSection.kt")
        assertTrue(section.contains("backend: ChatBackendKind = ChatBuild.backendKind"))
        // The style line also has the roster gate's single-companion variant, so it picks with a when: placeholder first.
        assertTrue(section.contains("placeholder -> R.string.companion_style_for_placeholder\n"))
        listOf("companion_style_hint", "companion_flirting_subtitle").forEach {
            assertTrue(it, section.contains("R.string.${it}_placeholder else R.string.$it"))
        }
        assertTrue(src("onboarding/OnboardingScreen.kt").contains("onSelectCompanion, backend = chatBackend)"))
        val licences = src("settings/LicencesScreen.kt")
        assertTrue(licences.contains("LicenceNotices.forBackend(load(LicenceNotices.INDEX_ASSET), ChatBuild.backendKind)"))
        assertTrue(src("safety/SafetyScreens.kt").contains("SafetyProtocol.sectionsFor(ChatBuild.backendKind)"))
    }
}
