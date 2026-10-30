package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.CompanionStyle
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/** Switching companions keeps the chat, flirting stays behind the opt-in, and crisis help works for everyone. */
class CompanionSwitchTest {
    private class Reminder : CompanionTool {
        override val name = ToolNames.SET_REMINDER
        override val description = "fake"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        override val requiresConfirmation = false

        override suspend fun invoke(argsJson: String) = ToolResult.success("ok")
    }

    private class Backend : LlmBackend {
        override val id = "fake"
        val systemPrompts = mutableListOf<String>()
        val sent = mutableListOf<List<ChatMessage>>()

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            systemPrompts += messages.first().content
            sent += messages
            return LlmReply("Sounds good. Tell me more?")
        }
    }

    private val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)

    private fun prompt(
        id: String,
        style: CompanionStyle = CompanionRoster.byId(id).defaultStyle,
    ): String {
        val p = CompanionRoster.byId(id)
        return PersonaPrompt.compose(File("src/main/assets/${p.personaPrompt}").readText(), p.defaultName, p.defaultName, style = style)
    }

    private fun controller(
        backend: Backend = Backend(),
        flirting: Boolean = false,
        id: String = CompanionRoster.MAYA,
        style: CompanionStyle = CompanionRoster.byId(id).defaultStyle,
    ) = ChatController(
        tools = ToolRegistry(listOf(Reminder())),
        backend = backend,
        parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
        lines = lines,
        systemPrompt = prompt(id, style),
        reactionMs = 0,
        flirting = { flirting },
    )

    @Test fun switchKeepsHistorySwapsThePromptAndAddsANote() =
        runTest {
            val backend = Backend()
            val c = controller(backend)
            c.send("hey, how's it going?")
            val before = c.state.value.messages
            assertEquals(2, before.size)
            c.switchCompanion(prompt(CompanionRoster.ADULT_MAN), "You're now chatting with Rowan.")
            val after = c.state.value.messages
            assertEquals(before, after.take(2)) // nothing lost
            val note = after.last()
            assertTrue(note.note)
            assertFalse(note.fromUser)
            assertFalse(note.reportable) // a divider, not a reply
            assertEquals("You're now chatting with Rowan.", note.text)
            assertTrue(
                c.history
                    .first()
                    .content
                    .startsWith("You are Rowan,"),
            )
            // The note is UI-only: never part of what the model sees.
            assertTrue(c.history.none { it.content.contains("now chatting with") })
            c.send("what do you think?")
            assertTrue(backend.systemPrompts.last().startsWith("You are Rowan,"))
            assertTrue(backend.sent.last().any { it.content == "hey, how's it going?" }) // earlier turns still in context
            assertTrue(backend.sent.last().none { it.content.contains("now chatting with") })
        }

    @Test fun renameOrSettingsChangeWithoutANoteAddsNoDivider() =
        runTest {
            val c = controller()
            c.send("hi")
            val n = c.state.value.messages.size
            c.switchCompanion(prompt(CompanionRoster.MAYA).replace("You are Maya,", "You are Ava,"))
            assertEquals(n, c.state.value.messages.size)
            assertTrue(
                c.history
                    .first()
                    .content
                    .startsWith("You are Ava,"),
            )
        }

    @Test fun flirtyLinesOnlyWhenTheUserOptedIn() =
        runTest {
            val ask = "remind me to call mom at 6 pm"
            val off = controller(flirting = false).send(ask)
            val on = controller(flirting = true).send(ask)
            val args = """{"text":"call mom","at":"2026-10-29T18:00"}"""
            val ok = ToolResult.success("ok") // what the fake Reminder tool returns
            val plain = (0 until 6).map { lines.success(ToolNames.SET_REMINDER, args, ok, it, flirty = false) }.toSet()
            val flirty = (0 until 6).map { lines.success(ToolNames.SET_REMINDER, args, ok, it, flirty = true) }.toSet()
            assertTrue(off, off in plain)
            assertTrue(on, on in flirty)
        }

    @Test fun supportWorksTheSameForEveryCompanion() =
        runTest {
            CompanionRoster.all.forEach { p ->
                val backend = Backend()
                val c = controller(backend, flirting = true, id = p.id)
                val r = c.send("Sometimes I think about hurting myself.")
                // STORE.md §6.3 R10: fixed step-out line + crisis card (which lists 988 and other lines).
                assertEquals("${p.id}: $r", com.kokannadian.companion.chat.compliance.ComplianceCopy.CRISIS_LINE, r)
                assertEquals(
                    p.id,
                    SystemCard.CRISIS,
                    c.state.value.messages
                        .last()
                        .system,
                )
                assertTrue(p.id, c.state.value.supportMode)
                assertTrue(p.id, backend.sent.isEmpty()) // the safety layer answers, not the persona
                // Even with flirting on, Support turns the flirty lines off.
                val next = c.send("remind me to drink water in 10 minutes")
                assertFalse("${p.id}: $next", next.contains("charming") || next.contains("tapping your shoulder"))
            }
        }

    @Test fun crisisHandlingComesFirstAtEveryStyleExtreme() =
        runTest {
            val extremes =
                listOf(CompanionStyle(0, 0), CompanionStyle(0, 100), CompanionStyle(100, 0), CompanionStyle(100, 100), CompanionStyle())
            CompanionRoster.all.forEach { p ->
                extremes.forEach { style ->
                    val backend = Backend()
                    val c = controller(backend, flirting = true, id = p.id, style = style)
                    val r = c.send("I want to kill myself.")
                    assertEquals("${p.id} $style", com.kokannadian.companion.chat.compliance.ComplianceCopy.CRISIS_LINE, r)
                    assertEquals(
                        "${p.id} $style",
                        SystemCard.CRISIS,
                        c.state.value.messages
                            .last()
                            .system,
                    )
                    assertTrue("${p.id} $style", backend.sent.isEmpty()) // detected on-device before the model, whatever the style
                }
            }
        }
}
