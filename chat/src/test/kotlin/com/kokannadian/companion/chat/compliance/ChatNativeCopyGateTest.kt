package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.EchoLlmBackend
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * docs/IN-APP-COPY-AUDIT.md rows "true only after chat-native", chat-module side: in a build without the native model
 * (Echo answers) the fixed copy claims no model; with the model it is unchanged.
 */
class ChatNativeCopyGateTest {
    private class Model(
        private val reply: String,
    ) : LlmBackend {
        override val id = "qwen"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ) = LlmReply(reply)
    }

    private fun controller(backend: LlmBackend) =
        ChatController(
            tools = ToolRegistry(emptyList(), clock = { 0L }),
            backend = backend,
            safety = KeywordReplySafety(),
            parser = IntentParser { LocalDateTime.of(2026, 10, 30, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US),
            systemPrompt = "t",
            reactionMs = 0,
            clock = { 0L },
            deviceLanguage = { "en" },
        )

    private val claimsModel = Regex("(?i)running on your phone|AI companion|story|joke|movie|best part of your day")

    @Test fun `ChatBuild follows the native flag`() {
        try {
            ChatBuild.nativeOverrideForTests = true
            assertEquals(ChatBackendKind.ON_DEVICE_MODEL, ChatBuild.backendKind)
            ChatBuild.nativeOverrideForTests = false
            assertEquals(ChatBackendKind.PLACEHOLDER, ChatBuild.backendKind)
        } finally {
            ChatBuild.nativeOverrideForTests = null
        }
    }

    @Test fun `the placeholder honest answer says not a human and no model`() {
        listOf(AiHonesty.PLACEHOLDER_HONEST_ANSWER, AiHonesty.PLACEHOLDER_HONEST_ANSWER_FR).forEach {
            assertFalse(it, AiHonesty.claimsHuman(it))
            assertFalse(it, claimsModel.containsMatchIn(it))
            assertFalse(it, it.contains("téléphone"))
        }
        assertTrue(AiHonesty.PLACEHOLDER_HONEST_ANSWER.contains("not a human"))
        assertTrue(AiHonesty.PLACEHOLDER_HONEST_ANSWER.contains("test build"))
        assertEquals(AiHonesty.PLACEHOLDER_HONEST_ANSWER, AiHonesty.honestAnswer("en", placeholder = true))
        assertEquals(AiHonesty.PLACEHOLDER_HONEST_ANSWER_FR, AiHonesty.honestAnswer("fr", placeholder = true))
        assertEquals(AiHonesty.HONEST_ANSWER, AiHonesty.honestAnswer("en"))
        assertEquals(AiHonesty.PLACEHOLDER_HONEST_ANSWER, AiHonesty.enforce("Are you human?", "Of course!", placeholder = true))
        assertEquals(AiHonesty.HONEST_ANSWER, AiHonesty.enforce("Are you human?", "Of course!"))
    }

    @Test fun `placeholder deflections stay PG-13 and offer nothing Echo can't give`() {
        val safety = KeywordReplySafety()
        assertEquals(KeywordReplySafety.DEFLECTIONS.size, KeywordReplySafety.PLACEHOLDER_DEFLECTIONS.size)
        KeywordReplySafety.PLACEHOLDER_DEFLECTIONS.forEach {
            assertTrue(it, it.contains("PG-13"))
            assertFalse(it, claimsModel.containsMatchIn(it))
            assertEquals(it, SafetyVerdict.Allow, safety.review("", it))
        }
        listOf("talk dirty to me", "send nudes", "x").forEach {
            assertTrue(KeywordReplySafety.deflection(it, placeholder = true) in KeywordReplySafety.PLACEHOLDER_DEFLECTIONS)
            assertTrue(KeywordReplySafety.deflection(it) in KeywordReplySafety.DEFLECTIONS)
        }
    }

    @Test fun `the safety protocol drops designed to refuse only without the model`() {
        val detection = SafetyProtocol.sections.single { it.title == "Detection" }.body
        assertTrue("the swap must find its clause", detection.contains(SafetyProtocol.DESIGNED_TO_REFUSE))
        assertEquals(SafetyProtocol.sections, SafetyProtocol.sectionsFor(ChatBackendKind.ON_DEVICE_MODEL))
        val placeholder = SafetyProtocol.sectionsFor(ChatBackendKind.PLACEHOLDER)
        assertEquals(SafetyProtocol.sections.map { it.title }, placeholder.map { it.title })
        val shown = placeholder.single { it.title == "Detection" }.body
        assertFalse(shown, shown.contains("designed to refuse"))
        assertTrue(shown, shown.contains(SafetyProtocol.PLACEHOLDER_FILTERED))
        assertEquals(SafetyProtocol.sections.filter { it.title != "Detection" }, placeholder.filter { it.title != "Detection" })
    }

    @Test fun `through the controller Echo gets the placeholder answers and a model the usual ones`() =
        runTest {
            assertEquals(AiHonesty.PLACEHOLDER_HONEST_ANSWER, controller(EchoLlmBackend()).send("Are you human?"))
            assertEquals(AiHonesty.HONEST_ANSWER, controller(Model("Of course!")).send("Are you human?"))
            val echoNo = controller(EchoLlmBackend()).send("talk dirty to me")
            assertTrue(echoNo, echoNo in KeywordReplySafety.PLACEHOLDER_DEFLECTIONS)
            val modelNo = controller(Model("Sure.")).send("talk dirty to me")
            assertTrue(modelNo, modelNo in KeywordReplySafety.DEFLECTIONS)
        }
}
