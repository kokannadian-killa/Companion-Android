package com.kokannadian.companion.core.intent

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Scores [FallbackIntentParser] on its alarm day-word dev set (`fallback/alarm-day-words-dev.tsv`,
 * feature/alarm-day-words): "alarm for 7 tomorrow" is 7 am, "alarm for 7 today" the am / pm still ahead today. set_alarm
 * only carries hour + minute and the clock app rings at the next one, so a day word is kept only when that ring falls on
 * the day named; otherwise null. Each row names its own clock. Written from scratch, independent of the M2 fixtures and
 * the frozen set. Every row must pass.
 */
class FallbackAlarmDayWordsDevTest {
    private val zone = ZoneId.of("America/Regina")
    private val day = LocalDate.of(2026, 11, 16)

    private data class Row(
        val now: LocalTime,
        val tool: String?,
        val args: Map<String, String>,
        val text: String,
    )

    private fun rows(): List<Row> =
        requireNotNull(javaClass.classLoader!!.getResource("fallback/alarm-day-words-dev.tsv"))
            .readText()
            .lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { l ->
                val (now, tool, args, text) = l.split('\t')
                Row(
                    LocalTime.parse(now),
                    tool.takeIf { it != "-" },
                    args.split('|').filter { it.isNotBlank() }.associate { it.substringBefore('=') to it.substringAfter('=') },
                    text,
                )
            }

    private fun parserAt(t: LocalTime) = FallbackIntentParser(Clock.fixed(day.atTime(t).atZone(zone).toInstant(), zone), zone)

    private fun arg(
        json: String,
        key: String,
    ): String? = Regex("\"" + Regex.escape(key) + "\":([^,}]+)").find(json)?.groupValues?.get(1)

    @Test fun devSetPasses() {
        val rows = rows()
        val failed = mutableListOf<String>()
        var positives = 0
        var negatives = 0
        var falsePositives = 0
        for (r in rows) {
            val call = parserAt(r.now).parse(r.text)
            val ok =
                if (r.tool == null) {
                    negatives++
                    (call == null).also { if (!it) falsePositives++ }
                } else {
                    positives++
                    call?.name == r.tool && r.args.all { (k, v) -> arg(call.argsJson, k) == v }
                }
            if (!ok) failed += "${r.now} ${r.tool ?: "-"} <- ${r.text} => $call"
        }
        println(
            "FallbackIntentParser on fallback/alarm-day-words-dev.tsv: positives ${positives - failed.count { !it.contains(" - <- ") }}" +
                " of $positives, negatives ${negatives - falsePositives} of $negatives (false positives: $falsePositives)",
        )
        assertEquals(failed.joinToString("\n"), 0, failed.size)
        assertEquals(0, falsePositives)
    }

    @Test fun aDayWordIsKeptOnlyWhenTheNextRingFallsOnThatDay() {
        // Every minute of the day: the proposed h:mm must ring on the day the words name (next h:mm after now).
        for (minute in 0 until 24 * 60) {
            val now = LocalTime.of(minute / 60, minute % 60)
            for ((text, tomorrow) in listOf(
                "alarm for 7 today" to false,
                "alarm for 7 tomorrow" to true,
                "alarm for 7pm tomorrow" to true,
            )) {
                val call = parserAt(now).parse(text) ?: continue
                assertEquals(ToolNames.SET_ALARM, call.name)
                val h = arg(call.argsJson, "hour")!!.toInt()
                val m = arg(call.argsJson, "minute")!!.toInt()
                assertEquals("$text at $now", tomorrow, !LocalTime.of(h, m).isAfter(now))
            }
        }
    }
}
