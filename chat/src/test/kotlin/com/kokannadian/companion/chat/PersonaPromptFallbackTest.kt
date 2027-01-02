package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/**
 * ChatSession builds the controller with [PersonaPrompt.loadOrFallback]: an unreadable persona asset gives the built-in
 * [PersonaPrompt.FALLBACK_TEMPLATE] (with every Hard rule) instead of throwing in the constructor; the normal path is
 * exactly [PersonaPrompt.load]'s text.
 */
class PersonaPromptFallbackTest {
    private val maya = CompanionRoster.default

    private fun asset(path: String) = File("src/main/assets/$path").readText()

    private fun section(
        text: String,
        start: String,
        end: String,
    ): String = text.substring(text.indexOf(start), text.indexOf(end, text.indexOf(start))).trimEnd()

    private val throwingLoad: () -> String = { throw FileNotFoundException("persona/system_prompt.md") }

    @Test fun `the normal path is byte-identical to load`() {
        val normal = PersonaPrompt.compose(asset(maya.personaPrompt), maya.defaultName, maya.defaultName)
        assertSame(normal, PersonaPrompt.orFallback(maya) { normal })
        assertFalse(normal.startsWith(PersonaPrompt.FALLBACK_TEMPLATE.substringBefore("\n")))
    }

    @Test fun `an unreadable asset gives the fallback prompt with every hard rule and flirting off`() {
        val prompt = PersonaPrompt.orFallback(maya, throwingLoad)
        assertEquals(PersonaPrompt.compose(PersonaPrompt.FALLBACK_TEMPLATE, maya.defaultName, maya.defaultName), prompt)
        assertTrue(prompt.startsWith("You are Maya, an AI companion"))
        assertFalse("placeholders are filled", prompt.contains("{{"))
        val rules = section(asset(maya.personaPrompt), "## Hard rules", "## Example exchanges")
        assertTrue("every Hard rule, verbatim", prompt.contains(rules))
        for (n in 1..7) assertTrue("rule $n", prompt.contains("\n$n. "))
        assertTrue(prompt.contains("call or text 988"))
        assertTrue(prompt.contains("- Flirting: " + PersonaPrompt.FLIRTING_OFF))
        assertTrue(prompt.contains(PersonaPrompt.SETTINGS_NEVER_OVERRIDE_RULES))
    }

    @Test fun `the fallback's hard rules and tools sections match every persona asset`() {
        val fallback = PersonaPrompt.FALLBACK_TEMPLATE
        val inFallback = section(fallback, "## Hard rules", "## Getting things done")
        for (p in CompanionRoster.all) {
            val text = asset(p.personaPrompt)
            assertEquals(p.id, section(text, "## Hard rules", "## Getting things done"), inFallback)
            assertTrue(p.id, fallback.endsWith(section(text, "## Getting things done", "## Example exchanges")))
        }
        // The Maya asset too (system_prompt.md is the legacy path; same rules).
        assertTrue(asset(PersonaPrompt.ASSET_PATH).contains(inFallback))
    }

    @Test fun `cancellation and errors are not swallowed`() {
        val cancel = CancellationException("stop")
        try {
            PersonaPrompt.orFallback(maya) { throw cancel }
            fail("expected CancellationException")
        } catch (e: CancellationException) {
            assertSame(cancel, e)
        }
        try {
            PersonaPrompt.orFallback(maya) { throw OutOfMemoryError("oom") }
            fail("expected OutOfMemoryError")
        } catch (e: OutOfMemoryError) {
            // Errors propagate
        }
    }

    private class Backend : LlmBackend {
        override val id = "fake"
        val systemPrompts = mutableListOf<String>()

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            systemPrompts += messages.first().content
            return LlmReply("Sounds good. Tell me more?")
        }
    }

    @Test fun `a controller built with a throwing load still works and uses the fallback prompt`() =
        runTest {
            val backend = Backend()
            val c =
                ChatController(
                    tools = ToolRegistry(emptyList()),
                    backend = backend,
                    parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                    lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
                    systemPrompt = PersonaPrompt.orFallback(maya, throwingLoad),
                    reactionMs = 0,
                    streamChunkDelayMs = 0,
                    deviceLanguage = { "en" },
                )
            c.send("hey, how's it going?")
            assertTrue(backend.systemPrompts.isNotEmpty())
            val sys = backend.systemPrompts.last()
            assertTrue(sys.startsWith("You are Maya, an AI companion"))
            assertTrue(sys.contains("## Hard rules"))
            assertTrue(sys.contains("call or text 988"))
            val last =
                c.state.value.messages
                    .last()
            assertFalse("the controller answered", last.fromUser)
        }

    @Test fun `ChatSession builds the controller with loadOrFallback`() {
        val src = File("../app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt").readText()
        assertTrue(
            src.contains("systemPrompt = PersonaPrompt.loadOrFallback(app, CompanionRoster.default, confirmedAdult = isConfirmedAdult())"),
        )
        assertFalse(src.contains("systemPrompt = PersonaPrompt.load(app"))
    }
}
