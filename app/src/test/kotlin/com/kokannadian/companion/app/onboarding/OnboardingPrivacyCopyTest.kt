package com.kokannadian.companion.app.onboarding

import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.core.permissions.PermissionStatus.DENIED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The onboarding Privacy page says the chat model runs on this device only when the native model answers or will
 * answer ([ChatBackendKind.ON_DEVICE_MODEL]); a build with Echo only says the replies are a placeholder, not AI.
 * Also checks that the app wires the real backend into both the Privacy page and the R2/R3 banner.
 */
class OnboardingPrivacyCopyTest {
    private val main = File("src/main/kotlin/com/kokannadian/companion/app")
    private val onDevice =
        "The chat model runs right here on this device, so your conversations aren't sent to a server to get my replies."

    @Test fun `native active gives the on-device privacy line`() {
        val body = OnboardingPage.Privacy.bodyFor("App", "Maya", ChatBackendKind.ON_DEVICE_MODEL)
        assertEquals("$onDevice And I always ask first before I change anything on your phone.", body)
        // No French on-device line yet: a French device gets the English one (like the rest of onboarding).
        assertEquals(body, OnboardingPage.Privacy.bodyFor("App", "Maya", ChatBackendKind.ON_DEVICE_MODEL, "fr"))
    }

    @Test fun `echo gives the placeholder privacy line in English and French`() {
        assertEquals(
            "Test build: you're not chatting with a person, and chat replies are a placeholder, not AI. " +
                "And I always ask first before I change anything on your phone.",
            OnboardingPage.Privacy.bodyFor("App", "Maya", ChatBackendKind.PLACEHOLDER, "en"),
        )
        val fr = OnboardingPage.Privacy.bodyFor("App", "Maya", ChatBackendKind.PLACEHOLDER, "fr-CA")
        assertTrue(
            fr,
            fr.startsWith(
                "Version de test : tu ne discutes pas avec une personne, et les réponses du chat sont un texte de remplacement, pas une IA. ",
            ),
        )
        listOf("en", "fr").forEach {
            assertFalse(OnboardingPage.Privacy.bodyFor("App", "Maya", ChatBackendKind.PLACEHOLDER, it).contains("runs right here"))
        }
    }

    @Test fun `a caller that forgets the backend gets the placeholder and no token is left`() {
        val body = OnboardingPage.Privacy.bodyFor("App")
        assertTrue(body, body.startsWith(ComplianceCopy.PLACEHOLDER_NOTICE))
        OnboardingPage.pagesFor(34, DENIED, DENIED).forEach { p ->
            ChatBackendKind.entries.forEach { k -> assertFalse(p.bodyFor("App", "Maya", k).contains(CHAT_MODEL_TOKEN)) }
        }
        assertEquals(onDevice, OnboardingPage.chatModelLine(ChatBackendKind.ON_DEVICE_MODEL))
        assertEquals(ComplianceCopy.PLACEHOLDER_NOTICE_FR, OnboardingPage.chatModelLine(ChatBackendKind.PLACEHOLDER, "fr"))
    }

    @Test fun `the app passes the real backend to onboarding and the AI banner`() {
        val session = File(main, "chat/ChatSession.kt").readText()
        // C: the copy comes from the compile-time flag (BuildConfig.CHAT_NATIVE), never from a library load on Main.
        assertTrue(session.contains("ChatBackendKind.of(nativeCompiledIn = nativeCompiledIn, localModelActive = backend.isLocal)"))
        assertTrue(session.contains("val nativeCompiledIn: Boolean = nativeOverrideForTests ?: ChatBuildConfig.CHAT_NATIVE"))
        assertFalse(session.contains("llama.isAvailable"))
        assertTrue(session.contains("controller.showAiNotice(ComplianceCopy.aiNoticeBanner(backendKind, Locale.getDefault().language))"))
        // Every banner goes through that function (no bare controller.showAiNotice() left).
        assertFalse(session.contains("controller.showAiNotice()"))
        assertTrue(File(main, "MainActivity.kt").readText().contains("chatBackend = session.backendKind"))
        assertTrue(
            File(main, "onboarding/OnboardingScreen.kt").readText().contains("localizedBody(page, app, companionName, chatBackend, "),
        )
    }
}
