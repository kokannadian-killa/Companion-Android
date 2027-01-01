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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Switching companions starts the new one fresh (the bubbles stay), flirting stays behind the opt-in, and crisis help
 * works for everyone.
 */
class CompanionSwitchTest {
    private class Reminder(
        override val requiresConfirmation: Boolean = false,
    ) : CompanionTool {
        override val name = ToolNames.SET_REMINDER
        override val description = "fake"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""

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
        confirmedAdult = { true },
    )

    private suspend fun ChatController.switchTo(
        id: String,
        note: String? = null,
    ) = switchCompanion(prompt(id), note, companionId = id)

    @Test fun anotherCompanionStartsFreshButTheBubblesStayAndTheNoteIsUiOnly() =
        runTest {
            val backend = Backend()
            val c = controller(backend)
            c.send("hey, how's it going?")
            val before = c.state.value.messages
            assertEquals(2, before.size)
            c.switchTo(CompanionRoster.ADULT_MAN, "You're now chatting with Rowan.")
            val after = c.state.value.messages
            assertEquals(before, after.take(2)) // nothing the user wrote is lost from view
            val note = after.last()
            assertTrue(note.note)
            assertFalse(note.fromUser)
            assertFalse(note.reportable) // a divider, not a reply
            assertEquals("You're now chatting with Rowan.", note.text)
            // The model history is the new system prompt alone: nothing of Maya's turns.
            assertEquals(1, c.history.size)
            assertTrue(
                c.history
                    .single()
                    .content
                    .startsWith("You are Rowan,"),
            )
            c.send("what do you think?")
            assertTrue(backend.systemPrompts.last().startsWith("You are Rowan,"))
            assertTrue(backend.sent.last().none { it.content == "hey, how's it going?" }) // no history bleed
            assertTrue(backend.sent.last().none { it.content.contains("Maya") || it.content.contains("now chatting with") })
        }

    @Test fun switchingBackAndForthNeverCarriesATurnAcrossCompanions() =
        runTest {
            val backend = Backend()
            val c = controller(backend)
            c.send("my secret is purple")
            c.switchTo(CompanionRoster.ADULT_MAN)
            c.send("hello Rowan")
            c.switchTo(CompanionRoster.MAYA)
            c.send("hello again")
            val last = backend.sent.last().map { it.content }
            assertTrue(last.none { it.contains("purple") || it.contains("hello Rowan") })
            assertEquals(listOf("hello again"), last.drop(1).take(1))
        }

    @Test fun theSameCompanionKeepsItsHistoryOnARenameOrStyleChange() =
        runTest {
            val backend = Backend()
            val c = controller(backend)
            c.send("hi there")
            c.switchTo(CompanionRoster.MAYA)
            assertEquals(3, c.history.size) // system, user, reply
            c.send("still here?")
            assertTrue(backend.sent.last().any { it.content == "hi there" })
        }

    @Test fun aReplyInFlightForThePreviousCompanionIsStoppedAndNeverLandsInTheNewOnesHistory() =
        runTest {
            val started = CompletableDeferred<Unit>()
            val hang =
                object : LlmBackend {
                    override val id = "fake"

                    override suspend fun complete(
                        messages: List<ChatMessage>,
                        toolsJsonSchema: String?,
                    ): LlmReply {
                        started.complete(Unit)
                        awaitCancellation()
                    }
                }
            val c =
                ChatController(
                    tools = ToolRegistry(listOf(Reminder())),
                    backend = hang,
                    parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                    lines = lines,
                    systemPrompt = prompt(CompanionRoster.MAYA),
                    reactionMs = 0,
                )
            val turn = async { c.send("tell me a long story") }
            runCurrent()
            assertTrue(started.isCompleted)
            assertTrue(c.state.value.busy)
            c.switchTo(CompanionRoster.ADULT_MAN, "You're now chatting with Rowan.")
            assertEquals("", turn.await()) // the old turn ends quietly
            assertFalse(c.state.value.busy)
            assertEquals(1, c.history.size)
            assertTrue(
                c.history
                    .single()
                    .content
                    .startsWith("You are Rowan,"),
            )
            assertEquals(
                "You're now chatting with Rowan.",
                c.state.value.messages
                    .last()
                    .text,
            )
            assertTrue(
                c.state.value.messages
                    .none { !it.fromUser && !it.note && it.text.isNotBlank() },
            )
        }

    @Test fun aCardStillWaitingForThePreviousCompanionIsWithdrawnOnASwitch() =
        runTest {
            val c =
                ChatController(
                    tools = ToolRegistry(listOf(Reminder(requiresConfirmation = true))),
                    backend = Backend(),
                    parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                    lines = lines,
                    systemPrompt = prompt(CompanionRoster.MAYA),
                    reactionMs = 0,
                )
            c.send("remind me to call mom at 6 pm")
            assertTrue(c.state.value.pending is PendingAction.Confirm) // Maya is asking
            c.switchTo(CompanionRoster.ADULT_WOMAN)
            assertEquals(null, c.state.value.pending)
            assertEquals(1, c.history.size)
        }

    @Test fun renameOrSettingsChangeWithoutANoteAddsNoDivider() =
        runTest {
            val c = controller()
            c.send("hi")
            val n = c.state.value.messages.size
            c.switchCompanion(prompt(CompanionRoster.MAYA).replace("You are Maya,", "You are Ava,"), companionId = CompanionRoster.MAYA)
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
            val flirty =
                (0 until 6)
                    .map {
                        lines.success(
                            ToolNames.SET_REMINDER,
                            args,
                            ok,
                            it,
                            flirty = true,
                            confirmedAdult = true,
                        )
                    }.toSet()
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
                assertFalse("${p.id}: $next", next.contains("charming") || next.contains("officially nudged"))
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
