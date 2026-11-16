package com.kokannadian.companion.chat.persona

/**
 * Strips instructional "Label:" prefixes that the on-device model sometimes copies out of the
 * persona templates into a shown reply (K23, Rowan / flirting on, C11: "Wear ask: I'm sorry…").
 *
 * The label list is derived from the "Declining and redirecting" section of a system prompt or
 * template — not an arbitrary word list — so ordinary text such as "6:00 PM" is left alone.
 * [strip] only removes a known label; it does not change the rest of the draft. Callers must still
 * run [com.kokannadian.companion.chat.safety.KeywordReplySafety] on the stripped text (never skip
 * or loosen the filter).
 */
object TemplateLabelStrip {
    private val midLineLabel = Regex("""\b([A-Z][A-Za-z]+(?: [a-z]+){0,3}):""")

    /**
     * Instructional labels in the "Declining and redirecting" section of [prompt], including
     * mid-bullet tags such as "Wear ask:".
     */
    fun labelsFrom(prompt: String): Set<String> {
        val section = decliningSection(prompt) ?: return emptySet()
        val labels = linkedSetOf<String>()
        for (raw in section.lineSequence()) {
            val line = raw.trim()
            if (!line.startsWith("- ")) continue
            val body = line.removePrefix("- ")
            val colon = body.indexOf(':')
            if (colon in 1..80 && !body.take(colon).contains('"')) {
                labels += body.take(colon + 1).trim()
            }
            labels += midLineLabelsOutsideQuotes(body)
        }
        return labels.filter { it.endsWith(':') && it.length in 3..80 }.toSet()
    }

    /**
     * Removes known [labels] when they appear as a prefix at the start of [text], after a newline,
     * or after sentence punctuation. The leftover wording is unchanged.
     */
    fun strip(
        text: String,
        labels: Collection<String>,
    ): String {
        if (text.isEmpty() || labels.isEmpty()) return text
        val ordered =
            labels
                .map { it.trim() }
                .filter { it.endsWith(':') && it.length >= 3 }
                .distinct()
                .sortedByDescending { it.length }
        if (ordered.isEmpty()) return text
        var out = text
        var changed = true
        while (changed) {
            changed = false
            for (label in ordered) {
                val next = stripOne(out, label)
                if (next != out) {
                    out = next
                    changed = true
                }
            }
        }
        return out
    }

    private fun decliningSection(prompt: String): String? {
        val parts = prompt.split(Regex("(?m)^## "))
        return parts
            .firstOrNull { it.startsWith("Declining and redirecting") }
            ?.substringAfter('\n', missingDelimiterValue = "")
    }

    private fun midLineLabelsOutsideQuotes(body: String): List<String> {
        val unquoted = body.replace(Regex("\"[^\"]*\""), " ")
        return midLineLabel.findAll(unquoted).map { it.value }.toList()
    }

    private fun stripOne(
        text: String,
        label: String,
    ): String {
        val pattern = Regex("""(^|[\n\r]+|[.!?]\s+)""" + Regex.escape(label) + """\s*""", RegexOption.IGNORE_CASE)
        return pattern.replace(text) { it.groupValues[1] }
    }
}
