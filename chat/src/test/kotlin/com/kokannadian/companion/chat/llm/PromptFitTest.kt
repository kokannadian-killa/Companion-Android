package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.ChatMessage.Role
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Send path, long input: the prompt stays inside the context window, so a 10k-character message or a long chat no
 * longer makes every later reply fail ("prompt too long", rc -2, then "my brain hiccuped" for the rest of the process).
 */
class PromptFitTest {
    /** About one token per 4 chars, like a real BPE vocab on English; a code point never counts as less than one. */
    private val count: (String) -> Int? = { s -> (s.codePointCount(0, s.length) + 3) / 4 }
    private val template = ChatTemplate.CHATML
    private val system = ChatMessage(Role.SYSTEM, "You are Maya. ".repeat(200)) // ~700 tokens, like persona + tools

    private fun tokens(m: List<ChatMessage>) = count(template.format(m))!!

    private fun chat(turns: Int): List<ChatMessage> =
        listOf(system) +
            (1..turns).flatMap {
                listOf(
                    ChatMessage(Role.USER, "message $it " + "words ".repeat(60)),
                    ChatMessage(Role.ASSISTANT, "reply $it " + "sure ".repeat(40)),
                )
            }

    @Test fun `a prompt that fits is returned unchanged, the same list`() {
        val m = chat(3) + ChatMessage(Role.USER, "hi")
        assertSame(m, PromptFit.fit(m, template, 4096, 320, count))
    }

    @Test fun `no context length or no tokenizer means no change`() {
        val m = chat(200)
        assertSame(m, PromptFit.fit(m, template, null, 320, count))
        assertSame(m, PromptFit.fit(m, template, 4096, 320) { null })
    }

    @Test fun `a long chat keeps the persona and the newest turns, opening on a user turn`() {
        val m = chat(300) + ChatMessage(Role.USER, "the newest question")
        val out = PromptFit.fit(m, template, 3072, 320, count)
        assertTrue(tokens(out) <= 3072 - 320 - PromptFit.MARGIN)
        assertEquals(system, out.first())
        assertEquals(Role.USER, out[1].role)
        assertEquals("the newest question", out.last().content)
        assertEquals(m.takeLast(out.size - 1), out.drop(1)) // a suffix: nothing reordered or edited
        assertTrue("several turns kept, not just the last", out.size > 5)
    }

    @Test fun `one 10k-character message is cut at its start with a marker and fits`() {
        val long = "I want to tell you about my day. ".repeat(320) // 10,560 chars
        val m = chat(2) + ChatMessage(Role.USER, long)
        val out = PromptFit.fit(m, template, 3072, 320, count) // the low-RAM window (RamPolicy CONTEXT_FLOOR)
        assertTrue(tokens(out) <= 3072 - 320 - PromptFit.MARGIN)
        val last = out.last().content
        assertTrue(last.endsWith(PromptFit.TRUNCATED))
        assertTrue(long.startsWith(last.removeSuffix(PromptFit.TRUNCATED)))
        assertEquals(listOf(system, out.last()), out) // older turns gave way to the newest message
    }

    @Test fun `cutting emoji, RTL and combining text never splits a surrogate pair`() {
        listOf("😀", "👍🏽", "שלום ", "مرحبا ", "e\u0301", "🇨🇦").forEach { unit ->
            val text = unit.repeat(12_000 / unit.length)
            val out = PromptFit.fit(listOf(system, ChatMessage(Role.USER, text)), template, 2048, 320, count)
            val kept = out.last().content
            assertTrue(tokens(out) <= 2048 - 320 - PromptFit.MARGIN)
            kept.forEachIndexed { i, c ->
                val pairedHigh = i + 1 < kept.length && Character.isLowSurrogate(kept[i + 1])
                val pairedLow = i > 0 && Character.isHighSurrogate(kept[i - 1])
                if (Character.isHighSurrogate(c)) assertTrue("$unit: lone high surrogate at $i", pairedHigh)
                if (Character.isLowSurrogate(c)) assertTrue("$unit: lone low surrogate at $i", pairedLow)
            }
        }
        listOf(1, 2, 3).forEach { assertFalse(Character.isHighSurrogate(PromptFit.cut("a😀b", it).lastOrNull() ?: 'a')) }
    }

    @Test fun `a persona too big for the window is left to the native check`() {
        val huge = listOf(ChatMessage(Role.SYSTEM, "x".repeat(20_000)), ChatMessage(Role.USER, "hi"))
        assertSame(huge, PromptFit.fit(huge, template, 2048, 320, count))
    }

    @Test fun `LocalLlmBackend sends the fitted prompt, and the unchanged one without a context length`() =
        runTest {
            class Engine(
                override val contextLength: Int?,
            ) : LlmEngine {
                var prompt = ""
                override val isLoaded = true

                override suspend fun load(config: ModelConfig) = Unit

                override fun generate(
                    prompt: String,
                    params: GenerationParams,
                ): Flow<String> {
                    this.prompt = prompt
                    return flowOf("Okay.")
                }

                override fun cancel() = Unit

                override suspend fun unload() = Unit

                override fun countTokens(text: String) = count(text)
            }
            val m = chat(300) + ChatMessage(Role.USER, "what now? " + "very long ".repeat(2_000))
            val fitted = Engine(4096)
            LocalLlmBackend(fitted, template).complete(m, null)
            assertTrue(count(fitted.prompt)!! <= 4096 - GenerationParams().maxTokens - PromptFit.MARGIN)
            assertTrue(fitted.prompt.contains(PromptFit.TRUNCATED + "<|im_end|>"))
            val plain = Engine(null)
            LocalLlmBackend(plain, template).complete(m, null)
            assertEquals(template.format(m), plain.prompt)
        }
}
