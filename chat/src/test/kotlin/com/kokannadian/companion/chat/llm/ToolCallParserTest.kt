package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.chat.json.MiniJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallParserTest {
    @Test fun extractsQwenToolCalls() {
        val raw = "Sure!\n<tool_call>\n{\"name\": \"start_timer\", \"arguments\": {\"seconds\": 300, \"label\": \"tea\"}}\n</tool_call>"
        val p = ToolCallParser.parse(raw)
        assertEquals("Sure!", p.visibleText.trim())
        assertEquals(1, p.calls.size)
        assertEquals("start_timer", p.calls[0].name)
        val args = MiniJson.parseObject(p.calls[0].argsJson)!!
        assertEquals(300L, (args["seconds"] as Number).toLong())
        assertEquals("tea", args["label"])
    }

    @Test fun ignoresMalformedAndPlainText() {
        assertTrue(ToolCallParser.parse("just chatting").calls.isEmpty())
        assertTrue(ToolCallParser.parse("<tool_call>{oops</tool_call>").calls.isEmpty())
    }

    @Test fun countsInvalidBlocksSoTheControllerKnowsATryFailed() {
        assertEquals(0, ToolCallParser.parse("just chatting").invalidCalls)
        assertEquals(1, ToolCallParser.parse("<tool_call>{oops</tool_call>").invalidCalls)
        val p = ToolCallParser.parse("""Done! <tool_call>{"name": "add_calendar_event", "arguments": "oops"}</tool_call>""")
        assertTrue(p.calls.isEmpty())
        assertEquals(1, p.invalidCalls)
        assertEquals("Done!", p.visibleText)
    }

    @Test fun miniJsonRoundTrip() {
        val s = MiniJson.obj("a" to "x\"y\n", "b" to 3, "c" to null, "d" to listOf(true, false))
        val back = MiniJson.parseObject(s)!!
        assertEquals("x\"y\n", back["a"])
        assertEquals(3L, (back["b"] as Number).toLong())
        assertTrue("c" !in back)
        assertEquals(listOf(true, false), back["d"])
    }

    @Test fun stopStringsAreHeldBackAndCut() {
        val m = StopStringMatcher(listOf("<|im_end|>"))
        val out = StringBuilder()
        listOf("Hel", "lo <|im", "_end|> junk").forEach { out.append(m.push(it)) }
        out.append(m.flush())
        assertEquals("Hello ", out.toString())
    }

    @Test fun chatMlTemplate() {
        val s =
            ChatTemplate.CHATML.format(
                listOf(
                    com.kokannadian.companion.core.llm
                        .ChatMessage(com.kokannadian.companion.core.llm.ChatMessage.Role.SYSTEM, "sys"),
                    com.kokannadian.companion.core.llm
                        .ChatMessage(com.kokannadian.companion.core.llm.ChatMessage.Role.USER, "hi"),
                ),
            )
        assertTrue(s, s.contains("<|im_start|>system\nsys<|im_end|>"))
        assertTrue(s, s.trimEnd().endsWith("<|im_start|>assistant"))
    }
}
