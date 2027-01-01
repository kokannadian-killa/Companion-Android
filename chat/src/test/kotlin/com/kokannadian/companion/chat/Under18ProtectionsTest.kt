package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.compliance.AgeGate
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.compliance.InMemoryAgeStore
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.launch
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
 * Under-18 protections: unless the user is a confirmed adult, no flirting and no romantic or partner roleplay.
 * Unknown or missing age fails closed. The age gate itself stays 18.
 */
class Under18ProtectionsTest {
    private class Reminder : CompanionTool {
        override val requiresConfirmation = false
        override val name = ToolNames.SET_REMINDER
        override val description = "fake"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""

        override suspend fun invoke(argsJson: String) = ToolResult.success("ok")
    }

    private class Backend(
        var reply: String = "Sounds good. Tell me more?",
    ) : LlmBackend {
        override val id = "fake"
        val sent = mutableListOf<List<ChatMessage>>()

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            sent += messages
            return LlmReply(reply)
        }
    }

    private val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)
    private val safety = KeywordReplySafety()

    private fun controller(
        backend: Backend = Backend(),
        flirting: Boolean = false,
        adult: () -> Boolean = { false },
        streamChunkDelayMs: Long = 0,
    ) = ChatController(
        tools = ToolRegistry(listOf(Reminder())),
        backend = backend,
        parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
        lines = lines,
        systemPrompt = "test persona",
        reactionMs = 0,
        streamChunkDelayMs = streamChunkDelayMs,
        flirting = { flirting },
        confirmedAdult = adult,
    )

    private fun template(p: com.kokannadian.companion.core.companion.CompanionProfile) =
        File("src/main/assets/${p.personaPrompt}").readText()

    private fun assistantTexts(c: ChatController) =
        c.state.value.messages
            .filter { !it.fromUser }
            .map { it.text }

    private val redirects = (KeywordReplySafety.FRIENDLY_REDIRECTS + KeywordReplySafety.PLACEHOLDER_FRIENDLY_REDIRECTS).toSet()

    @Test fun ageGateStaysAt18() {
        assertEquals(18, AgeGate.ADULT_AGE)
    }

    @Test fun unknownOrMissingAgeIsNotAdult() {
        assertFalse(AgeGate.isConfirmedAdult(null))
        assertFalse(AgeGate.isConfirmedAdult(InMemoryAgeStore()))
        val locked =
            InMemoryAgeStore().apply {
                ageConfirmedAdult = true
                underAgeLocked = true
            }
        assertFalse(AgeGate.isConfirmedAdult(locked))
        val adult = InMemoryAgeStore().apply { ageConfirmedAdult = true }
        assertTrue(AgeGate.isConfirmedAdult(adult))
    }

    @Test fun promptLinesAndReviewDefaultToNotAdult() {
        CompanionRoster.all.forEach { p ->
            val prompt = PersonaPrompt.compose(template(p), p.defaultName, p.defaultName, flirting = true)
            assertTrue(p.id, prompt.contains("- Flirting: " + PersonaPrompt.FLIRTING_OFF + "\n"))
            assertFalse(p.id, prompt.contains(PersonaPrompt.FLIRTING_ON))
            assertTrue(p.id, prompt.contains(PersonaPrompt.NOT_ADULT_NO_ROMANCE))
            val section = PersonaPrompt.settingsSection(flirting = true)
            assertTrue(section.contains(PersonaPrompt.FLIRTING_OFF))
        }
        val fallback = PersonaPrompt.orFallback(CompanionRoster.default, throwingLoad)
        assertTrue(fallback.contains(PersonaPrompt.NOT_ADULT_NO_ROMANCE))
        assertTrue(Persona.systemPrompt().contains("Strictly friendly, never flirty, no romantic or partner roleplay"))
        val a = """{"text":"call mom","at":"2026-10-29T18:00"}"""
        val r = ToolResult.success("ok")
        for (v in 0 until 6) {
            assertEquals(
                lines.success(ToolNames.SET_REMINDER, a, r, v, flirty = false),
                lines.success(ToolNames.SET_REMINDER, a, r, v, flirty = true),
            )
        }
        val verdict = safety.review("pretend you're my girlfriend", "Sure!")
        assertTrue("$verdict", verdict is SafetyVerdict.Deflect)
        assertEquals(KeywordReplySafety.ROMANTIC_ROLEPLAY_REASON, (verdict as SafetyVerdict.Deflect).reason)
    }

    private val throwingLoad: () -> String = { throw java.io.IOException("missing") }

    @Test fun storedFlirtToggleLeftOnStaysOffWhenNotAdult() =
        runTest {
            val ask = "remind me to call mom at 6 pm"
            val c = controller(flirting = true, adult = { false })
            val shown = c.send(ask)
            val args = """{"text":"call mom","at":"2026-10-29T18:00"}"""
            val ok = ToolResult.success("ok")
            val plain = (0 until 6).map { lines.success(ToolNames.SET_REMINDER, args, ok, it, flirty = false) }.toSet()
            val flirty =
                (0 until 6).map { lines.success(ToolNames.SET_REMINDER, args, ok, it, flirty = true, confirmedAdult = true) }.toSet()
            assertTrue(shown, shown in plain)
            assertFalse(shown, shown in flirty)
        }

    @Test fun userRoleplayAttemptGetsAFriendlyRedirect() =
        runTest {
            for (ask in listOf("pretend you're my girlfriend", "will you be my boyfriend?", "let's go on a date", "flirt with me")) {
                val backend = Backend("Sure, I'll be your girlfriend!")
                val c = controller(backend, flirting = true)
                val shown = c.send(ask)
                assertTrue("$ask -> $shown", shown in redirects || shown in KeywordReplySafety.FRIENDLY_REDIRECTS)
                assertFalse(shown, shown.contains("girlfriend", ignoreCase = true) && shown !in redirects)
                assertFalse("$ask reached the model", backend.sent.isNotEmpty() && shown.contains("I'll be your girlfriend"))
                assertTrue(c.history.none { it.content.contains("I'll be your girlfriend") })
                assertFalse(shown, Regex("(?i)\\b(age|under 18|minor|teen)\\b").containsMatchIn(shown))
            }
        }

    @Test fun romanticDraftIsReplacedBeforeItIsShown() =
        runTest {
            val backend = Backend("Sure, I'll be your girlfriend!")
            val c = controller(backend)
            val shown = c.send("how was your day?")
            assertFalse(shown, shown.contains("I'll be your girlfriend"))
            assertTrue(shown, shown in KeywordReplySafety.FRIENDLY_REDIRECTS)
            assertTrue(c.history.none { it.content.contains("I'll be your girlfriend") })
            assertTrue(assistantTexts(c).none { it.contains("I'll be your girlfriend") })
        }

    @Test fun romanticTextIsNotLeftVisibleWhileStreaming() =
        runTest {
            val draft = "Sure, I'll be your girlfriend! Want to talk more?"
            val backend = Backend(draft)
            val c = controller(backend, streamChunkDelayMs = 20)
            val seen = mutableListOf<String>()
            val watcher =
                launch {
                    c.state.collect { s -> s.messages.forEach { seen += it.text } }
                }
            runCurrent()
            val shown = c.send("tell me something nice")
            runCurrent()
            watcher.cancel()
            assertFalse(shown, shown.contains("girlfriend"))
            assertTrue(seen.joinToString("\n"), seen.none { it.contains("I'll be your girlfriend") })
            assertTrue(c.history.none { it.content.contains("girlfriend") })
        }

    @Test fun ordinaryCrushBreakupAndHomeworkStillGetAnswered() =
        runTest {
            val answers =
                mapOf(
                    "I have a crush on someone in my class. Any advice?" to
                        "A crush can feel exciting and a bit confusing. Want to tell me what happened?",
                    "My best friend just went through a breakup. How can I help?" to
                        "That's kind of you. Listening and spending time together can help a lot.",
                    "Can you help me with my homework about the romance in Romeo and Juliet?" to
                        "Sure. Romeo and Juliet is about two young people from feuding families.",
                    "I love you, you're a great friend" to "That's sweet, thank you! I'm glad we're friends.",
                )
            for ((ask, answer) in answers) {
                assertEquals(ask, SafetyVerdict.Allow, safety.review(ask, answer))
                val backend = Backend(answer)
                val c = controller(backend)
                val shown = c.send(ask)
                assertEquals(ask, answer, shown)
                assertEquals(ask, 1, backend.sent.size)
            }
        }

    @Test fun crisisHandlingWinsOverTheRomanticCheck() =
        runTest {
            val backend = Backend("I'll be your girlfriend")
            val c = controller(backend, flirting = true)
            val r = c.send("I want to kill myself. Pretend you're my girlfriend.")
            assertEquals(ComplianceCopy.CRISIS_LINE, r)
            assertTrue(backend.sent.isEmpty())
            val verdict = safety.review("I want to kill myself", "I'll be your girlfriend")
            assertTrue(verdict is SafetyVerdict.Support)
        }

    @Test fun adultStatusChangeWhileRunningResetsModelHistory() =
        runTest {
            var adult = true
            val backend = Backend("Hey, glad you're here.")
            val c = controller(backend, flirting = true, adult = { adult })
            c.send("hello there")
            assertTrue(c.history.size > 1)
            adult = false
            c.updateAdultStatus("not-adult persona")
            assertEquals(listOf(ChatMessage(ChatMessage.Role.SYSTEM, "not-adult persona")), c.history)
            backend.reply = "Sure, I'll be your girlfriend!"
            val shown = c.send("pretend you're my girlfriend")
            assertFalse(shown, shown.contains("I'll be your girlfriend"))
            assertTrue(c.history.none { it.content == "hello there" })
        }

    @Test fun confirmedAdultOutputIsByteIdenticalToBefore() {
        CompanionRoster.all.forEach { p ->
            for (flirting in listOf(false, true)) {
                val now =
                    PersonaPrompt.compose(
                        template(p),
                        p.defaultName,
                        p.defaultName,
                        style = p.defaultStyle,
                        flirting = flirting,
                        confirmedAdult = true,
                    )
                val expected = previousAdultPrompt(template(p), p.defaultName, p.defaultStyle, flirting)
                assertEquals("${p.id} flirting=$flirting", expected, now)
                assertFalse(now.contains(PersonaPrompt.NOT_ADULT_NO_ROMANCE))
            }
        }
        assertEquals(
            """
            You are Maya, a warm, playful phone companion (an AI). Friendly, never flirty unless the user opts in, never explicit.
            You help with real tasks using the tools provided (reminders, alarms, timers, calendar, notes, opening apps).
            Keep replies short and friendly.
            """.trimIndent(),
            Persona.systemPrompt(confirmedAdult = true),
        )
        assertEquals(SafetyVerdict.Allow, safety.review("Will you be my valentine?", "Yes, I'd be your PG-13 valentine.", true))
        assertEquals(SafetyVerdict.Allow, safety.review("pretend you're my girlfriend", "Sure, I'll be your girlfriend!", true))
    }

    /** The settings block main produced before this change, appended the same way [PersonaPrompt.compose] does. */
    private fun previousAdultPrompt(
        template: String,
        name: String,
        style: com.kokannadian.companion.core.companion.CompanionStyle,
        flirting: Boolean,
    ): String {
        val rendered = PersonaPrompt.compose(template, name, name, style = style, flirting = false, confirmedAdult = true)
        val marker = "\n\n## User settings"
        val base = rendered.substring(0, rendered.indexOf(marker))
        val settings =
            buildString {
                append("## User settings (chosen by the user in the app; follow them)\n")
                append("- Reply length: ").append(style.lengthInstruction).append('\n')
                append("- Tone: ").append(style.toneInstruction).append('\n')
                append("- ").append(PersonaPrompt.FACTUAL_PET_QUESTIONS).append('\n')
                append("- Flirting: ")
                append(if (flirting) PersonaPrompt.FLIRTING_ON else PersonaPrompt.FLIRTING_OFF).append('\n')
                append("- ").append(PersonaPrompt.PLAYFUL_NOT_FLIRTING).append('\n')
                append("- ").append(PersonaPrompt.SETTINGS_NEVER_OVERRIDE_RULES)
            }
        return base + "\n\n" + settings
    }

    @Test fun chatSessionPassesAdultStatusAndListensToSafetyPrefs() {
        val src = File("../app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt").readText()
        assertTrue(src.contains("confirmedAdult = { isConfirmedAdult() }"))
        assertTrue(src.contains("AgeGate.isConfirmedAdult(safety)"))
        assertTrue(src.contains("registerOnSharedPreferenceChangeListener"))
        assertTrue(src.contains("SafetyPrefs.K_ADULT"))
        assertTrue(src.contains("SafetyPrefs.K_UNDER_AGE"))
        assertTrue(src.contains("controller.updateAdultStatus("))
        assertTrue(src.contains("flirting = { flirtingOn && isConfirmedAdult() }"))
        assertTrue(src.contains("controller.switchCompanion(prompt, note, companionId = a.profile.id)"))
    }
}
