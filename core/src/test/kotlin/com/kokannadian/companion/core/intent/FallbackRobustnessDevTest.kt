package com.kokannadian.companion.core.intent

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Scores [FallbackIntentParser] on its own robustness dev set (`fallback/robustness-dev.tsv`: slang, paraphrases and
 * typos for delete_note, one-off reminders, open_app and alarms, plus negatives that must stay null). Written for
 * feature/fallback-robustness, independent of the M2 fixtures. Prints a per-tool table; every row must pass.
 */
class FallbackRobustnessDevTest {
    private val zone = ZoneId.of("America/Regina")
    private val clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 12, 0).atZone(zone).toInstant(), zone)

    private data class Row(
        val tool: String?,
        val args: Map<String, String>,
        val text: String,
    )

    private fun load(): Pair<List<String>, List<Row>> {
        val lines = requireNotNull(javaClass.classLoader!!.getResource("fallback/robustness-dev.tsv")).readText().lines()
        val apps =
            lines
                .firstOrNull { it.startsWith("#apps:") }
                ?.removePrefix("#apps:")
                ?.split(',')
                ?.map { it.trim() } ?: emptyList()
        val rows =
            lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { l ->
                val (tool, args, text) = l.split('\t')
                Row(
                    tool.takeIf { it != "-" },
                    args.split('|').filter { it.isNotBlank() }.associate { it.substringBefore('=') to it.substringAfter('=') },
                    text,
                )
            }
        return apps to rows
    }

    /** The value of top-level [key] in the parser's flat args JSON (string unquoted), or null. */
    private fun arg(
        json: String,
        key: String,
    ): String? {
        val m = Regex("\"" + Regex.escape(key) + "\":(\"((?:[^\"\\\\]|\\\\.)*)\"|[^,}]+)").find(json) ?: return null
        return if (m.groupValues[1].startsWith("\"")) m.groupValues[2] else m.groupValues[1]
    }

    private fun passes(
        p: FallbackIntentParser,
        r: Row,
    ): Boolean {
        val call = p.parse(r.text)
        if (r.tool == null) return call == null
        if (call?.name != r.tool) return false
        return r.args.all { (k, v) -> arg(call.argsJson, k)?.equals(v, ignoreCase = true) == true }
    }

    @Test fun devSetPasses() {
        val (apps, rows) = load()
        val p = FallbackIntentParser(clock, zone, appLabels = { apps })
        val failed = mutableListOf<String>()
        val byTool = linkedMapOf<String, IntArray>()
        for (r in rows) {
            val ok = passes(p, r)
            val k = r.tool ?: "negatives (null)"
            byTool.getOrPut(k) { IntArray(2) }.let {
                it[1]++
                if (ok) it[0]++
            }
            if (!ok) failed += "${r.tool ?: "-"} <- ${r.text} => ${p.parse(r.text)}"
        }
        val table = StringBuilder("FallbackIntentParser on fallback/robustness-dev.tsv\n| Tool | Pass | Total |\n|---|---:|---:|\n")
        byTool.forEach { (k, v) -> table.append("| $k | ${v[0]} | ${v[1]} |\n") }
        val pass = byTool.values.sumOf { it[0] }
        table.append("| **all** | **$pass** | **${rows.size}** |\n")
        println(table)
        failed.forEach { println("FAIL $it") }
        assertEquals("failing rows:\n" + failed.joinToString("\n"), 0, failed.size)
    }

    @Test
    fun `app labels are optional, may fail, and a typo only matches one app`() {
        val none = FallbackIntentParser(clock, zone)
        assertEquals(null, none.parse("open komot"))
        assertEquals("open_app", none.parse("bounce me over to Slack")?.name)
        val broken = FallbackIntentParser(clock, zone, appLabels = { throw IllegalStateException("no catalog") })
        assertEquals("""{"app_name":"Spotify"}""", broken.parse("open spotify")?.argsJson)
        val twins = FallbackIntentParser(clock, zone, appLabels = { listOf("Notely", "Notelo") })
        assertEquals(null, twins.parse("open notelx"))
        assertEquals("""{"app_name":"Notely"}""", twins.parse("open notely")?.argsJson)
    }
}
