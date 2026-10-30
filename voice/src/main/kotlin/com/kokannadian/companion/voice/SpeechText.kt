package com.kokannadian.companion.voice

/**
 * Turns a finished chat reply (as shown in the bubble) into the text the TTS engine reads. Pure and JVM-testable;
 * [VoiceController.sayReply] applies it to every reply and card prompt, for both the system voice and Piper.
 *
 * - **Markdown is never read aloud; the words are kept.** `**bold**`, `*italic*`, `_italic_`, `~~strike~~`,
 *   `` `code` `` and fenced code blocks lose their markers, and headings, list bullets and numbers, blockquote `>`
 *   and horizontal rules are dropped. `[text](url)` and `![alt](url)` become the text, and a bare or `<…>` URL
 *   becomes "link". Table rows are read as "cell, cell." and divider rows are dropped.
 * - **Roleplay actions are skipped.** A single-asterisk span that stands on its own, such as `*smiles*` at the
 *   start or end of a line or between sentences, is a stage direction. Reading "smiles" aloud sounds wrong, so it
 *   is left out. A single-asterisk span between two words ("I *really* mean it") is emphasis and is read.
 * - **Emoji and other pictographs are skipped**, including ZWJ sequences, skin tones, flags, keycaps and
 *   variation selectors, so the engine never reads names like "smiling face with hearts".
 * - **Everything else is left as written**, including French and other languages, accents, apostrophes (' and ’),
 *   and the punctuation the engine uses for prosody (. , ! ? … : ; « » – —). A heading, list item or table row
 *   without closing punctuation gets a "." so the engine pauses there instead of running lines together.
 */
object SpeechText {
    fun clean(text: String): String {
        if (text.isBlank()) return ""
        val lines = mutableListOf<String>()
        var inFence = false
        for (raw in text.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            if (FENCE.matches(raw)) {
                inFence = !inFence
                continue
            }
            if (inFence) {
                lines += raw.trim()
                continue
            }
            lines += cleanLine(raw) ?: continue
        }
        return lines
            .map { tidy(stripPictographs(it)) }
            .filter { it.isNotEmpty() && it.any(Char::isLetterOrDigit) }
            .joinToString("\n")
    }

    /** One non-code line; null drops it (rules, table dividers). */
    private fun cleanLine(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return ""
        if (RULE.matches(s) || TABLE_DIVIDER.matches(s)) return null
        var structural = false
        BLOCKQUOTE.find(s)?.let { s = s.substring(it.range.last + 1) }
        HEADING.find(s)?.let {
            s = s.substring(it.range.last + 1).trimEnd('#', ' ')
            structural = true
        }
        LIST_MARKER.find(s)?.let {
            s = s.substring(it.range.last + 1)
            structural = true
        }
        if (s.startsWith("|") || (s.endsWith("|") && s.count { it == '|' } >= 2)) {
            s =
                s
                    .trim('|')
                    .split('|')
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .joinToString(", ")
            structural = true
        }
        s = inline(s)
        if (structural && s.isNotEmpty() && s.last() !in CLOSING) s += "."
        return s
    }

    private fun inline(input: String): String {
        var s = input
        s = IMAGE.replace(s) { it.groupValues[1] }
        s = LINK.replace(s) { it.groupValues[1] }
        s = AUTOLINK.replace(s, "link")
        s = BARE_URL.replace(s) { m -> "link" + m.groupValues[2] }
        s = INLINE_CODE.replace(s) { it.groupValues[1] }
        s = BOLD_ITALIC_STARS.replace(s) { it.groupValues[1] }
        s = BOLD_STARS.replace(s) { it.groupValues[1] }
        s = BOLD_UNDERSCORES.replace(s) { it.groupValues[1] }
        s = STRIKE.replace(s) { it.groupValues[1] }
        s = actionsAndItalics(s)
        s = ITALIC_UNDERSCORE.replace(s) { it.groupValues[1] }
        return STRAY_STARS.replace(s, "")
    }

    /** `*x*` spans: stage directions are dropped, emphasis keeps its words. */
    private fun actionsAndItalics(s: String): String =
        SINGLE_STAR.replace(s) { m ->
            val before = s.substring(0, m.range.first).trimEnd()
            val after = s.substring(m.range.last + 1).trimStart()
            // Emphasis sits between words ("I *really* mean it", "*so*, okay"); a stage direction stands apart:
            // line start or end, after a sentence, before a new sentence or an emoji.
            val standsAlone =
                before.isEmpty() ||
                    before.last() in SENTENCE_END ||
                    before.last() == '(' ||
                    after.isEmpty() ||
                    after.first().isUpperCase() ||
                    !(after.first().isLetterOrDigit() || after.first() in ATTACHED)
            if (standsAlone) GAP.toString() else m.groupValues[1]
        }

    /** Drops emoji and pictographs code point by code point, with their joiners, modifiers and selectors. */
    private fun stripPictographs(s: String): String {
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            val n = Character.charCount(cp)
            val next = if (i + n < s.length) s.codePointAt(i + n) else -1
            when {
                isPictograph(cp) || isEmojiComponent(cp) -> out.append(GAP)
                // A text symbol in emoji presentation (©️, ↔️, ☺️) or a keycap (1️⃣, #⃣): drop it too.
                next == VS16 || next == KEYCAP -> out.append(GAP)
                else -> out.appendCodePoint(cp)
            }
            i += n
        }
        return out.toString()
    }

    private fun isPictograph(cp: Int): Boolean =
        cp in 0x1F000..0x1FAFF ||
            // mahjong, cards, enclosed, regional-indicator flags, pictographs, emoticons, transport…
            cp in 0x2600..0x27BF ||
            // misc symbols and dingbats (☀ ☕ ♥ ✨ ✅ ❤)
            cp in 0x2B00..0x2BFF ||
            // arrows and shapes (⬅ ⭐ ⭕)
            cp in 0x1FB00..0x1FBFF ||
            cp == 0x231A ||
            cp == 0x231B ||
            cp == 0x2328 ||
            cp == 0x23CF ||
            cp in 0x23E9..0x23FA ||
            // ⌚ ⌛ ⌨ ⏏ ⏩…⏺
            cp == 0x24C2 ||
            cp in 0x25AA..0x25AB ||
            cp == 0x25B6 ||
            cp == 0x25C0 ||
            cp in 0x25FB..0x25FE ||
            cp == 0x2934 ||
            cp == 0x2935 ||
            cp == 0x3030 ||
            cp == 0x303D ||
            cp == 0x3297 ||
            cp == 0x3299

    private fun isEmojiComponent(cp: Int): Boolean =
        cp == ZWJ || cp == VS16 || cp == VS15 || cp == KEYCAP || cp in 0xE0020..0xE007F // tags (subdivision flags)

    /**
     * Closes the gaps left where something was skipped. A gap right before punctuation takes its spaces with it
     * ("Great job 🎉!" reads "Great job!"), unless the reply had a space there, as French does ("génial 🎉 !" reads
     * "génial !"); any other gap becomes one space. Spacing the reply already had is untouched.
     */
    private fun tidy(s: String): String =
        s
            .replace(GAP_BEFORE_PUNCT) { m -> if (m.value.last().isWhitespace()) " " else "" }
            .replace(GAP_RUN, " ")
            .replace(EMPTY_PARENS, "")
            .replace(DOUBLE_SPACE, " ")
            .trim()

    /** Marks where something was skipped, until [tidy] closes it up (a private-use character, never in replies). */
    private const val GAP = '\uE000'
    private const val ZWJ = 0x200D
    private const val VS15 = 0xFE0E
    private const val VS16 = 0xFE0F
    private const val KEYCAP = 0x20E3
    private val SENTENCE_END = setOf('.', '!', '?', '…', ':', ';')
    private val ATTACHED = setOf(',', '\'', '’', '-', '–', '—', '"', '”', '»')
    private val CLOSING = SENTENCE_END + setOf(',', '»', '"', '”', ')')

    private val FENCE = Regex("^\\s*(```|~~~).*$")
    private val RULE = Regex("^([-*_])(\\s*\\1){2,}$")
    private val TABLE_DIVIDER = Regex("^\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?$")
    private val BLOCKQUOTE = Regex("^(>\\s?)+")
    private val HEADING = Regex("^#{1,6}\\s+")
    private val LIST_MARKER = Regex("^([-*+•▪◦]|\\d{1,3}[.)])\\s+")
    private val IMAGE = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
    private val LINK = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val AUTOLINK = Regex("<(https?://|www\\.)[^>\\s]+>")
    private val BARE_URL = Regex("(https?://|www\\.)[^\\s<>()\\[\\]]*?([.,!?;:]?)(?=\\s|$|[)\\]])")
    private val INLINE_CODE = Regex("`+([^`]+)`+")
    private val BOLD_ITALIC_STARS = Regex("\\*\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*\\*")
    private val BOLD_STARS = Regex("\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*")
    private val BOLD_UNDERSCORES = Regex("(?<![\\p{L}\\p{N}_])__(?=\\S)(.+?)(?<=\\S)__(?![\\p{L}\\p{N}_])")
    private val STRIKE = Regex("~~(?=\\S)(.+?)(?<=\\S)~~")
    private val SINGLE_STAR = Regex("(?<!\\*)\\*(?=\\S)([^*\\n]+?)(?<=\\S)\\*(?!\\*)")
    private val ITALIC_UNDERSCORE = Regex("(?<![\\p{L}\\p{N}_])_(?=\\S)([^_\\n]+?)(?<=\\S)_(?![\\p{L}\\p{N}_])")
    private val STRAY_STARS = Regex("\\*+(?=\\S)|(?<=\\S)\\*+")
    private val GAP_BEFORE_PUNCT = Regex("[ \\t]*\uE000[ \\t\uE000]*(?=[.,!?…:;)])")
    private val GAP_RUN = Regex("[ \\t]*\uE000[ \\t\uE000]*")
    private val EMPTY_PARENS = Regex("\\(\\s*\\)")
    private val DOUBLE_SPACE = Regex("[ \\t]{2,}")
}
