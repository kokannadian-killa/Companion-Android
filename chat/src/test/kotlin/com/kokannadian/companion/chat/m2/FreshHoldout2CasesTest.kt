package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreshHoldout2CasesTest {
    private val allowedTools =
        setOf(
            ToolNames.SET_REMINDER,
            ToolNames.SET_ALARM,
            ToolNames.START_TIMER,
            ToolNames.ADD_CALENDAR_EVENT,
            ToolNames.CREATE_NOTE,
            ToolNames.DELETE_NOTE,
            ToolNames.OPEN_APP,
            ToolNames.CANCEL_REMINDER,
            ToolAccuracyCases.NO_TOOL,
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
            "two_step",
            "no_tool",
            "cancel",
        )

    @Test
    fun `fresh holdout 2 has 40 unique utterances and covers every required category`() {
        val cases = ToolAccuracyCases.freshHoldout2
        assertEquals("fresh holdout 2 must have 40 utterances", 40, cases.size)
        assertEquals("case ids must be unique", cases.size, cases.map { it.id }.toSet().size)
        val categories = cases.map { it.category }.toSet()
        val missing = requiredCategories - categories
        assertTrue("missing categories: $missing", missing.isEmpty())
        cases.forEach { c ->
            assertTrue("${c.id} unexpected tool ${c.expectedTool}", c.expectedTool in allowedTools)
            assertTrue("${c.id} utterance is blank", c.utterance.isNotBlank())
        }
        val noTool = cases.filter { it.category == "no_tool" }
        assertTrue("need 5–8 no-tool rows, found ${noTool.size}", noTool.size in 5..8)
        noTool.forEach { c ->
            assertEquals("${c.id} no_tool rows must expect none", ToolAccuracyCases.NO_TOOL, c.expectedTool)
        }
        val cancels = cases.filter { it.category == "cancel" }
        assertTrue("need at least two cancel rows, found ${cancels.size}", cancels.size >= 2)
        cancels.forEach { c ->
            assertEquals("${c.id} cancel rows must expect cancel_reminder", ToolNames.CANCEL_REMINDER, c.expectedTool)
        }
        val twoStep = cases.filter { it.category == "two_step" }
        assertTrue("need at least two two-step rows, found ${twoStep.size}", twoStep.size >= 2)
        twoStep.forEach { c ->
            assertTrue(
                "${c.id} two-step primary must be a real tool",
                c.expectedTool in allowedTools && c.expectedTool != ToolAccuracyCases.NO_TOOL,
            )
            assertNotNull("${c.id} two-step must record a secondary tool", c.secondaryTool)
            assertTrue(
                "${c.id} secondary tool ${c.secondaryTool}",
                c.secondaryTool in allowedTools && c.secondaryTool != ToolAccuracyCases.NO_TOOL,
            )
            assertTrue("${c.id} secondary must differ from primary", c.secondaryTool != c.expectedTool)
        }
        val negations =
            noTool.filter { u ->
                val n = ToolAccuracyScorer.normalize(u.utterance)
                listOf("dont", "do not", "never", "no need").any { it in n }
            }
        assertTrue("need several negated no-tool rows, found ${negations.size}", negations.size >= 3)
    }

    @Test
    fun `fresh holdout 2 utterances are not the tuned, frozen, or fallback-holdout rows`() {
        val existing = mutableSetOf<String>()
        ToolAccuracyCases.all.forEach { existing += normalize(it.utterance) }
        ToolAccuracyCases.freshHoldout.forEach { existing += normalize(it.utterance) }
        val holdoutTsv =
            javaClass
                .getResourceAsStream("/m2/fallback-holdout.tsv")
                ?.bufferedReader()
                ?.readLines()
                ?: error("missing fallback-holdout.tsv")
        for (line in holdoutTsv) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val utterance = trimmed.substringBefore('\t')
            if (utterance.isNotBlank()) existing += normalize(utterance)
        }
        val overlaps = ToolAccuracyCases.freshHoldout2.filter { normalize(it.utterance) in existing }
        assertTrue(
            "fresh holdout 2 reuses an existing utterance:\n" + overlaps.joinToString("\n") { "${it.id}: ${it.utterance}" },
            overlaps.isEmpty(),
        )
    }

    @Test
    fun `the original 45-row fixture and frozen holdout are unchanged`() {
        val tuned = ToolAccuracyCases.all
        assertEquals(45, tuned.size)
        assertTrue(tuned.all { it.secondaryTool == null })
        assertTrue(tuned.none { it.expectedTool == ToolAccuracyCases.NO_TOOL })
        assertEquals("R01", tuned.first().id)
        assertEquals("O06", tuned.last().id)
        val frozen = ToolAccuracyCases.freshHoldout
        assertEquals(40, frozen.size)
    }

    @Test
    fun `fresh holdout 2 lines stay PG-13`() {
        val denylist =
            javaClass
                .getResourceAsStream("/pg13/denylist.txt")
                ?.bufferedReader()
                ?.readLines()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.startsWith("#") }
                ?: emptyList()
        assertTrue("pg13 denylist should be present", denylist.isNotEmpty())
        for (c in ToolAccuracyCases.freshHoldout2) {
            val hay =
                (
                    c.utterance + " " + c.expectedArgs.values.joinToString(" ") +
                        " " + c.secondaryArgs.values.joinToString(" ")
                ).lowercase()
            for (word in denylist) {
                val w = word.lowercase()
                if (w.isBlank()) continue
                assertFalse("${c.id} contains denylist token '$word'", Regex("\\b${Regex.escape(w)}\\b").containsMatchIn(hay))
            }
        }
    }

    @Test
    fun `cancel_reminder reuses the delete_note text scorer branch`() {
        val pass =
            ToolAccuracyScorer.score(
                ToolNames.CANCEL_REMINDER,
                mapOf("text" to "pressure washer"),
                ToolNames.CANCEL_REMINDER,
                """{"text":"pick up the pressure washer"}""",
            )
        assertTrue(pass.reason, pass.pass)
        val noTool =
            ToolAccuracyScorer.score(
                ToolAccuracyCases.NO_TOOL,
                emptyMap(),
                ToolNames.SET_ALARM,
                """{"hour":4,"minute":0}""",
            )
        assertFalse(noTool.pass)
        assertTrue(noTool.reason.contains("false action"))
    }

    private fun normalize(s: String): String = ToolAccuracyScorer.normalize(s)
}
