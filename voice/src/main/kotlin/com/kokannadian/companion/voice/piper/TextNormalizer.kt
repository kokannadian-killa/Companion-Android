package com.kokannadian.companion.voice.piper

/**
 * Spells out numbers before Piper sees the text: sherpa-onnx skips words missing from the lexicon, and digits are
 * never in it. Handles integers (with commas), decimals, percentages, simple money ($5, $3.50), times (5:30) and
 * "&". Everything else is left alone.
 */
object TextNormalizer {
    private val ONES =
        listOf(
            "zero",
            "one",
            "two",
            "three",
            "four",
            "five",
            "six",
            "seven",
            "eight",
            "nine",
            "ten",
            "eleven",
            "twelve",
            "thirteen",
            "fourteen",
            "fifteen",
            "sixteen",
            "seventeen",
            "eighteen",
            "nineteen",
        )
    private val TENS = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val SCALES =
        listOf(1_000_000_000_000L to "trillion", 1_000_000_000L to "billion", 1_000_000L to "million", 1_000L to "thousand")

    private val TIME = Regex("\\b(\\d{1,2}):(\\d{2})\\b")
    private val MONEY = Regex("\\$(\\d+(?:,\\d{3})*)(?:\\.(\\d{2}))?")
    private val NUMBER = Regex("\\d+(?:,\\d{3})*(?:\\.\\d+)?%?")

    fun normalize(text: String): String {
        var s = text.replace("&", " and ")
        s =
            TIME.replace(s) { m ->
                val h = m.groupValues[1].toLong()
                val min = m.groupValues[2].toLong()
                when {
                    min == 0L -> "${spell(h)} o'clock"
                    min < 10 -> "${spell(h)} oh ${spell(min)}"
                    else -> "${spell(h)} ${spell(min)}"
                }
            }
        s =
            MONEY.replace(s) { m ->
                val dollars = m.groupValues[1].replace(",", "").toLongOrNull() ?: return@replace m.value
                val cents = m.groupValues[2].takeIf { it.isNotEmpty() }?.toLong() ?: 0L
                buildString {
                    append(spell(dollars)).append(if (dollars == 1L) " dollar" else " dollars")
                    if (cents > 0) append(" and ").append(spell(cents)).append(if (cents == 1L) " cent" else " cents")
                }
            }
        return NUMBER
            .replace(s) { m -> spellNumber(m.value)?.let { " $it " } ?: m.value }
            .replace(Regex(" {2,}"), " ")
            .trim()
    }

    private fun spellNumber(token: String): String? {
        val percent = token.endsWith("%")
        val body = token.removeSuffix("%").replace(",", "")
        val whole = body.substringBefore('.').toLongOrNull() ?: return null
        val frac = body.substringAfter('.', "")
        val words =
            buildString {
                append(spell(whole))
                if (frac.isNotEmpty()) {
                    append(" point")
                    frac.forEach { append(' ').append(ONES[it - '0']) }
                }
                if (percent) append(" percent")
            }
        return words
    }

    /** English words for 0 <= [n] < 10^15. */
    fun spell(n: Long): String {
        require(n >= 0) { "negative" }
        if (n < 20) return ONES[n.toInt()]
        if (n < 100) return TENS[(n / 10).toInt()] + if (n % 10 != 0L) " " + ONES[(n % 10).toInt()] else ""
        if (n < 1000) return ONES[(n / 100).toInt()] + " hundred" + if (n % 100 != 0L) " " + spell(n % 100) else ""
        for ((scale, name) in SCALES) {
            if (n >= scale) {
                val rest = n % scale
                return spell(n / scale) + " " + name + if (rest != 0L) " " + spell(rest) else ""
            }
        }
        error("unreachable")
    }
}
