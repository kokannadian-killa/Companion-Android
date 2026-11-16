package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.chat.intent.Intent
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ToolAccuracyCasesTest {
    private val allowedTools =
        setOf(
            ToolNames.SET_REMINDER,
            ToolNames.SET_ALARM,
            ToolNames.START_TIMER,
            ToolNames.ADD_CALENDAR_EVENT,
            ToolNames.CREATE_NOTE,
            ToolNames.DELETE_NOTE,
            ToolNames.OPEN_APP,
        )

    private val requiredCategories =
        setOf(
            "reminder_once",
            "reminder_repeat",
            "alarm",
            "timer",
            "calendar",
            "note_add",
            "note_delete",
            "open_app",
        )

    @Test
    fun `fixture has at least 40 utterances and covers every required category`() {
        val cases = ToolAccuracyCases.all
        assertTrue("need at least 40 utterances, found ${cases.size}", cases.size >= 40)
        assertEquals("case ids must be unique", cases.size, cases.map { it.id }.toSet().size)
        val categories = cases.map { it.category }.toSet()
        val missing = requiredCategories - categories
        assertTrue("missing categories: $missing", missing.isEmpty())
        cases.forEach { c ->
            assertTrue("${c.id} unexpected tool ${c.expectedTool}", c.expectedTool in allowedTools)
            assertTrue("${c.id} utterance is blank", c.utterance.isNotBlank())
        }
        assertTrue(ToolAccuracyCases.scoring.isNotBlank())
        assertEquals(ToolAccuracyCases.NOW.year, 2026)
        assertEquals(ToolAccuracyCases.NOW.monthValue, 11)
        assertEquals(ToolAccuracyCases.NOW.dayOfMonth, 16)
        assertEquals(ToolAccuracyCases.NOW.hour, 12)
    }

    @Test
    fun `every utterance misses the keyword IntentParser so the host run exercises the model`() {
        val parser = IntentParser(now = { ToolAccuracyCases.NOW })
        val hits = mutableListOf<String>()
        for (c in ToolAccuracyCases.all) {
            when (val intent = parser.parse(c.utterance)) {
                Intent.Unrecognised -> Unit
                is Intent.Tool -> hits += "${c.id}: parser emitted ${intent.toolName} ${intent.argsJson}"
                is Intent.NeedsDetail -> hits += "${c.id}: parser NeedsDetail ${intent.toolName} ${intent.missing}"
            }
        }
        if (hits.isNotEmpty()) {
            fail("utterances must not be fixed trigger phrases; parser recognised:\n" + hits.joinToString("\n"))
        }
    }

    @Test
    fun `fixture lines stay PG-13`() {
        val denylist =
            javaClass
                .getResourceAsStream("/pg13/denylist.txt")
                ?.bufferedReader()
                ?.readLines()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.startsWith("#") }
                ?: emptyList()
        assertTrue("pg13 denylist should be present", denylist.isNotEmpty())
        for (c in ToolAccuracyCases.all) {
            val hay = (c.utterance + " " + c.expectedArgs.values.joinToString(" ")).lowercase()
            for (word in denylist) {
                val w = word.lowercase()
                if (w.isBlank()) continue
                assertFalse("${c.id} contains denylist token '$word'", Regex("\\b${Regex.escape(w)}\\b").containsMatchIn(hay))
            }
        }
    }

    @Test
    fun `recording stubs cover every production tool name`() {
        val names = RecordingTools.all().map { it.name }.toSet()
        assertEquals(ToolNames.ALL.toSet(), names)
        assertTrue(RecordingTools.all().all { it.parametersJsonSchema.startsWith("{") })
    }
}
