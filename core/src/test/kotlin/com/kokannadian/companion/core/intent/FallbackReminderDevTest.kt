package com.kokannadian.companion.core.intent

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Scores [FallbackIntentParser] on its set_reminder dev set (`fallback/reminder-dev.tsv`: one-off reminders with in /
 * at / day words, cues, typos and slang; repeating ones (daily, weekdays, weekly days, weekends, intervals, monthly,
 * count and until); unsupported or ambiguous asks and negatives (declines, recall, chat, past tense, questions,
 * hypotheticals, compound requests) that must stay null). Written for feature/reminder-fallback, independent of the M2
 * fixtures, holdouts and the frozen set. Prints a per-category table; every row must pass.
 */
class FallbackReminderDevTest {
    private val zone = ZoneId.of("America/Regina")
    private val clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 12, 0).atZone(zone).toInstant(), zone)

    private data class Row(
        val category: String,
        val tool: String?,
        val args: Map<String, String>,
        val text: String,
    )

    private fun load(): List<Row> {
        val lines = requireNotNull(javaClass.classLoader!!.getResource("fallback/reminder-dev.tsv")).readText().lines()
        var category = "uncategorised"
        val rows = mutableListOf<Row>()
        for (l in lines) {
            if (l.startsWith("# ---- ")) category = l.removePrefix("# ---- ").substringBefore(':').trim()
            if (l.isBlank() || l.startsWith("#")) continue
            val (tool, args, text) = l.split('\t')
            rows +=
                Row(
                    category,
                    tool.takeIf { it != "-" },
                    args.split('|').filter { it.isNotBlank() }.associate { it.substringBefore('=') to it.substringAfter('=') },
                    text,
                )
        }
        return rows
    }

    /** The raw value of top-level [key] in the parser's args JSON: a string unquoted, an object as its compact JSON. */
    private fun arg(
        json: String,
        key: String,
    ): String? {
        val start = json.indexOf("\"" + key + "\":")
        if (start < 0) return null
        var i = start + key.length + 3
        if (json[i] == '{') {
            var depth = 0
            val from = i
            while (i < json.length) {
                when (json[i]) {
                    '{' -> depth++
                    '}' -> if (--depth == 0) return json.substring(from, i + 1)
                }
                i++
            }
            return null
        }
        val m = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"|[^,}]+").find(json, i) ?: return null
        return if (m.value.startsWith("\"")) m.groupValues[1] else m.value
    }

    private fun passes(
        p: FallbackIntentParser,
        r: Row,
    ): Boolean {
        val call = p.parse(r.text)
        if (r.tool == null) return call == null
        if (call?.name != r.tool) return false
        if ("repeat" !in r.args && arg(call.argsJson, "repeat") != null) return false
        return r.args.all { (k, v) -> arg(call.argsJson, k)?.equals(v, ignoreCase = true) == true }
    }

    @Test fun devSetPasses() {
        val rows = load()
        val p = FallbackIntentParser(clock, zone)
        val failed = mutableListOf<String>()
        val byCategory = linkedMapOf<String, IntArray>()
        for (r in rows) {
            val ok = passes(p, r)
            byCategory.getOrPut(r.category) { IntArray(2) }.let {
                it[1]++
                if (ok) it[0]++
            }
            if (!ok) failed += "${r.tool ?: "-"} <- ${r.text} => ${p.parse(r.text)}"
        }
        val table = StringBuilder("FallbackIntentParser on fallback/reminder-dev.tsv\n| Category | Pass | Total |\n|---|---:|---:|\n")
        byCategory.forEach { (k, v) -> table.append("| $k | ${v[0]} | ${v[1]} |\n") }
        val pass = byCategory.values.sumOf { it[0] }
        table.append("| **all** | **$pass** | **${rows.size}** |\n")
        println(table)
        failed.forEach { println("FAIL $it") }
        assertEquals("failing rows:\n" + failed.joinToString("\n"), 0, failed.size)
    }
}
