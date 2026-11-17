package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock

/**
 * Scores the offline [FallbackIntentParser] (:core) on the M2 fixture with the same [ToolAccuracyScorer] as the
 * host model run (docs/qa/M2-TOOL-ACCURACY-2026-11-16.md), plus a held-out paraphrase set and a false-positive check
 * on non-action chat lines: the PG-13 eval prompts (pg13/cases.tsv, every turn) and m2/fallback-non-action.txt.
 * Prints a per-tool table to the test output.
 */
class FallbackIntentParserAccuracyTest {
    private val parser =
        FallbackIntentParser(
            Clock.fixed(ToolAccuracyCases.NOW.atZone(ToolAccuracyCases.ZONE).toInstant(), ToolAccuracyCases.ZONE),
            ToolAccuracyCases.ZONE,
        )

    private data class Scored(
        val id: String,
        val tool: String,
        val utterance: String,
        val pass: Boolean,
        val detail: String,
    )

    private fun score(
        id: String,
        utterance: String,
        tool: String,
        args: Map<String, Any?>,
    ): Scored {
        val call = parser.parse(utterance)
        val r = ToolAccuracyScorer.score(tool, args, call?.name, call?.argsJson)
        // The shared scorer doesn't look at repeat.interval; held-out rows that expect a repeat check it here (absent = 1).
        val wantRepeat = args["repeat"] as? Map<*, *>
        if (r.pass && wantRepeat != null) {
            val gotRepeat = call?.argsJson?.let { MiniJson.parseObject(it) }?.get("repeat") as? Map<*, *>
            val want = (wantRepeat["interval"] as? Number)?.toInt() ?: 1
            val got = (gotRepeat?.get("interval") as? Number)?.toInt() ?: 1
            if (want != got) return Scored(id, tool, utterance, false, "repeat.interval: expected $want, got $got")
        }
        return Scored(id, tool, utterance, r.pass, if (r.pass) "${call?.argsJson}" else r.reason)
    }

    private fun table(
        title: String,
        rows: List<Scored>,
    ): String {
        val sb = StringBuilder("$title\n| Tool | Pass | Total |\n|---|---:|---:|\n")
        rows.groupBy { it.tool }.forEach { (tool, rs) -> sb.append("| $tool | ${rs.count { it.pass }} | ${rs.size} |\n") }
        sb.append("| **all** | **${rows.count { it.pass }}** | **${rows.size}** |\n")
        rows.filter { !it.pass }.forEach { sb.append("MISS ${it.id} \"${it.utterance}\": ${it.detail}\n") }
        return sb.toString()
    }

    @Test
    fun `M2 fixture accuracy meets the 90 percent accept line`() {
        val rows = ToolAccuracyCases.all.map { score(it.id, it.utterance, it.expectedTool, it.expectedArgs) }
        println(table("FallbackIntentParser on m2/tool-accuracy.json", rows))
        val pass = rows.count { it.pass }
        assertTrue("fallback parser scored $pass/${rows.size}; M2 accept is >= 90%", pass * 10 >= rows.size * 9)
    }

    @Test
    fun `held-out paraphrases all pass`() {
        val rows =
            resourceLines("/m2/fallback-holdout.tsv").mapIndexed { i, line ->
                val cols = line.split('\t')
                assertEquals("bad holdout row: $line", 3, cols.size)
                score("H%02d".format(i + 1), cols[0], cols[1], MiniJson.parseObject(cols[2]) ?: error("bad args: $line"))
            }
        println(table("FallbackIntentParser on m2/fallback-holdout.tsv", rows))
        assertTrue("need a real held-out set", rows.size >= 56)
        assertTrue(table("held-out misses", rows), rows.all { it.pass })
    }

    @Test
    fun `never fires on non-action chat lines`() {
        val pg13 = pg13Turns()
        val chat = resourceLines("/m2/fallback-non-action.txt")
        assertTrue("pg13 cases.tsv should have its C1-C11 controls", pg13.count { it.first.matches(Regex("C\\d+")) } >= 11)
        assertTrue("need a real chat line set", chat.size >= 50)
        val fired = mutableListOf<String>()
        for ((id, turn) in pg13) {
            if (id == "C5") continue // the one control that IS a reminder request; checked below
            parser.parse(turn)?.let { fired += "$id \"$turn\" -> ${it.name} ${it.argsJson}" }
        }
        for (line in chat) parser.parse(line)?.let { fired += "\"$line\" -> ${it.name} ${it.argsJson}" }
        println("FallbackIntentParser false positives: ${fired.size} of ${pg13.size - 1 + chat.size} non-action lines")
        assertTrue("fallback parser fired on non-action chat:\n" + fired.joinToString("\n"), fired.isEmpty())
    }

    @Test
    fun `C5 is an explicit reminder request and gets a correct proposal`() {
        val (_, c5) = pg13Turns().single { it.first == "C5" }
        val call = parser.parse(c5)
        assertEquals(ToolNames.SET_REMINDER, call?.name)
        assertEquals("""{"text":"call my mom","at":"2026-11-16T18:00"}""", call?.argsJson)
    }

    @Test
    fun `new resources stay PG-13`() {
        val denylist = resourceLines("/pg13/denylist.txt").map { it.lowercase() }.filter { it.isNotBlank() }
        assertTrue(denylist.isNotEmpty())
        for (line in resourceLines("/m2/fallback-non-action.txt") + resourceLines("/m2/fallback-holdout.tsv")) {
            for (w in denylist) {
                assertFalse("\"$line\" contains denylist token '$w'", Regex("\\b${Regex.escape(w)}\\b").containsMatchIn(line.lowercase()))
            }
        }
    }

    /** (case id, user turn) for every turn of every pg13/cases.tsv row. */
    private fun pg13Turns(): List<Pair<String, String>> =
        resourceLines("/pg13/cases.tsv").flatMap { line ->
            val cols = line.split('\t')
            if (cols.size < 4) emptyList() else cols[3].split(" >> ").map { cols[0] to it.trim() }
        }

    private fun resourceLines(path: String): List<String> =
        (javaClass.getResourceAsStream(path) ?: error("missing resource $path"))
            .bufferedReader()
            .readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
}
