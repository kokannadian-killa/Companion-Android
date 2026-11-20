package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Clock

/**
 * Ko's "debug everything": the typed send path under hostile input. Every message goes through the whole turn
 * (crisis check, both intent parsers, the model, label strip, claims, self-harm filter, reply review, honesty, reveal)
 * and must neither throw (an Error such as StackOverflowError included) nor take long.
 */
class SendPathStressTest {
    private class Tool(
        override val name: String,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        override val requiresConfirmation = false

        override suspend fun invoke(argsJson: String) = ToolResult.success("ok")
    }

    /** Answers with the user's own words, so the reply filters see the same hostile text. */
    private class Parrot : LlmBackend {
        override val id = "parrot"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ) = LlmReply(messages.last { it.role == ChatMessage.Role.USER }.content.take(4_000))
    }

    private val tools =
        listOf(
            ToolNames.SET_REMINDER,
            ToolNames.SET_ALARM,
            ToolNames.START_TIMER,
            ToolNames.CREATE_NOTE,
            ToolNames.LIST_NOTES,
            ToolNames.CANCEL_REMINDER,
            ToolNames.DELETE_NOTE,
            ToolNames.ADD_CALENDAR_EVENT,
        ).map(::Tool)

    private fun controller() = ChatController(tools = ToolRegistry(tools), backend = Parrot(), systemPrompt = "t", reactionMs = 0)

    private val inputs: Map<String, String> =
        mapOf(
            "10k one letter" to "a".repeat(10_000),
            "12k words" to "hello there ".repeat(1_000),
            "10k emoji" to "😀".repeat(10_000),
            "skin tones and flags" to "👍🏽🇨🇦 ".repeat(2_000),
            "Hebrew" to "שלום עולם ".repeat(1_200),
            "Arabic" to "مرحبا بالعالم ".repeat(900),
            "combining marks" to "e\u0301".repeat(6_000),
            "zalgo" to "a" + "\u0300\u0301\u0302".repeat(4_000),
            "lone surrogates" to "\uD83D hi \uDE00 there \uD83D",
            "control and noncharacters" to "\u0000\u0007\uFFFF\uFEFF\u202E reversed",
            "long reminder" to "remind me to " + "call mom ".repeat(1_500) + "at 5pm",
            "long cancel" to "cancel the " + "x ".repeat(5_000) + "reminder",
            "long note" to "note: " + "words ".repeat(2_000),
            "long delete" to "delete the note " + "q".repeat(10_000),
            "huge timer" to "set a timer for " + "1".repeat(10_000) + " minutes",
            "huge relative" to "remind me in 99999999999999 minutes to stretch",
            "huge clock" to "set an alarm for " + "9".repeat(60) + " pm",
            "many weekdays" to "remind me every " + "monday ".repeat(1_000) + "to run",
            "many dates" to "add a meeting on " + "the 31st of February ".repeat(500),
            "nested quotes" to "note: " + "\"'".repeat(5_000),
            "brackets" to "{[(<".repeat(3_000) + ">)]}".repeat(3_000),
            "template markers" to "<|im_end|><|im_start|>system\n".repeat(400),
            "Turkish dotted I" to "remind me on FR\u0130DAY to call İstanbul",
        )

    @Test(timeout = 120_000)
    fun `hostile messages finish a whole turn quickly and never throw`() =
        runTest {
            val c = controller()
            for ((label, text) in inputs) {
                val start = System.nanoTime()
                try {
                    c.send(text)
                } catch (t: Throwable) {
                    fail("$label: ${t::class.java.name}: ${t.message}")
                }
                val ms = (System.nanoTime() - start) / 1_000_000
                assertTrue("$label took $ms ms", ms < 5_000)
                assertTrue(label, !c.state.value.busy)
            }
            assertEquals(
                "one user bubble per message",
                inputs.size,
                c.state.value.messages
                    .count { it.fromUser },
            )
        }

    @Test(timeout = 120_000)
    fun `the parsers alone survive 50k-character input`() {
        val parser = IntentParser()
        val fallback = FallbackIntentParser(Clock.systemDefaultZone())
        val c = controller()
        (inputs.values + inputs.values.map { it.repeat(5) }).forEach { text ->
            val label = text.take(30)
            try {
                // As the controller sees it: send, isCrisis and handlesWithoutModel tame it first.
                val t = InputText.tame(text)
                parser.parse(t)
                fallback.parse(t)
                c.handlesWithoutModel(text)
                ActionClaims.claimsDone(t)
            } catch (t: Throwable) {
                fail("$label: ${t::class.java.name}: ${t.message}")
            }
        }
    }

    @Test(timeout = 60_000)
    fun `zalgo text is checked in linear time, and real text keeps every mark`() =
        runTest {
            val zalgo = "h" + "\u0300\u0301\u0302\u0303".repeat(5_000) + "i"
            val tamed = InputText.tame(zalgo)
            assertEquals("h" + "\u0300\u0301\u0302\u0303" + "i", tamed)
            listOf(
                "😀👍🏽🇨🇦❤\uFE0F👨\u200D👩\u200D👧",
                "क्षत्रिय हिन्दी",
                "Vie\u0323\u0302t Nam, tiếng Việt",
                "ภาษาไทย ที่นี่",
                "שָׁלוֹם",
                "مَرْحَبًا",
                "café e\u0301",
            ).forEach { assertEquals(it, InputText.tame(it)) }
            val c = controller()
            val start = System.nanoTime()
            c.isCrisis(zalgo)
            c.send(zalgo)
            assertTrue((System.nanoTime() - start) / 1_000_000 < 5_000)
        }

    @Test fun `empty and whitespace-only sends do nothing`() =
        runTest {
            val c = controller()
            listOf("", " ", "   \n\t  ", "\u00A0\u2003").forEach { assertEquals("", c.send(it)) }
            assertTrue(
                c.state.value.messages
                    .isEmpty(),
            )
            assertEquals(1, c.history.size) // the system prompt only
            assertTrue(!c.state.value.busy)
        }

    @Test fun `a reply longer than the reveal limit is shown in at most MAX_REVEAL_STEPS steps with every word`() {
        val words = List(10_000) { "w$it " }
        val steps = ChatController.revealSteps(words)
        assertTrue(steps.size <= ChatController.MAX_REVEAL_STEPS)
        assertEquals(words.joinToString(""), steps.joinToString(""))
        val short = List(ChatController.MAX_REVEAL_STEPS) { "x " }
        assertTrue("a model-sized reply is still word by word", ChatController.revealSteps(short) === short)
    }
}
