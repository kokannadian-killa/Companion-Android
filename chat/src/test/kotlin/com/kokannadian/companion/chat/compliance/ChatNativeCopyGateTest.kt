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

    @Test fun `a release build shows the published safety protocol word for word`() {
        assertEquals(SafetyProtocol.sections, SafetyProtocol.sectionsFor(ChatBackendKind.ON_DEVICE_MODEL))
        val detection = SafetyProtocol.sections.single { it.title == "Detection" }.body
        assertEquals(
            "Every message you send is checked on your phone, before the companion replies, for signs of suicide, " +
                "self-harm or an eating disorder (English and French). The check runs without a network connection, " +
                "leans towards showing help when unsure, and every reply is also checked: companions are designed to " +
                "refuse and replies are filtered for self-harm methods or encouragement.",
            detection,
        )
        assertTrue("the swap must find its clause", detection.contains(SafetyProtocol.DESIGNED_TO_REFUSE))
        val response = SafetyProtocol.sections.single { it.title == "Response" }.body
        assertTrue("the swap must find its sentence", response.contains(SafetyProtocol.STAYS_SUPPORTIVE))
        try {
            ChatBuild.nativeOverrideForTests = true
            assertEquals(SafetyProtocol.sections, SafetyProtocol.sectionsFor(ChatBuild.backendKind))
        } finally {
            ChatBuild.nativeOverrideForTests = null
        }
    }

    @Test fun `a test build where Echo answers shows no companion replies claims in Settings Safety`() {
        val placeholder = SafetyProtocol.sectionsFor(ChatBackendKind.PLACEHOLDER)
        assertEquals(SafetyProtocol.sections.map { it.title }, placeholder.map { it.title })
        val detection = placeholder.single { it.title == "Detection" }.body
        assertEquals(SafetyProtocol.PLACEHOLDER_DETECTION, detection)
        assertTrue(detection, detection.contains("crisis card shows straight away"))
        assertTrue(detection, detection.contains("fixed placeholder, not AI"))
        val shown = placeholder.joinToString(" ") { it.body }
        listOf(
            "before the companion replies",
            "every reply is also checked",
            "designed to refuse",
            "companion stays supportive",
            "companion replies",
        ).forEach { assertFalse(it, shown.contains(it, ignoreCase = true)) }
        val response = placeholder.single { it.title == "Response" }.body
        assertTrue(response, response.contains(SafetyProtocol.PLACEHOLDER_FLIRTING_OFF))
        // Still true without the model: the fixed crisis line and card, trial/paywall rule, not-a-therapist line.
        assertTrue(response, response.contains("short fixed message") && response.contains("isn't a crisis service"))
        assertEquals(
            SafetyProtocol.sections.filter { it.title !in setOf("Detection", "Response") },
            placeholder.filter { it.title !in setOf("Detection", "Response") },
        )
        try {
            ChatBuild.nativeOverrideForTests = false
            assertEquals(placeholder, SafetyProtocol.sectionsFor(ChatBuild.backendKind))
        } finally {
            ChatBuild.nativeOverrideForTests = null
        }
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
