package com.kokannadian.companion.voice.piper

import java.io.BufferedReader
import java.io.Writer

/**
 * Turns the CMU Pronouncing Dictionary (ARPAbet) into a sherpa-onnx lexicon for Piper voices:
 * `word || p h o n e s`, one IPA code point per token, stress marks before the vowel.
 *
 * Why: the lexicon published with sherpa-onnx is built from espeak-ng's GPL `en_list`, and the Piper tarballs
 * carry GPL espeak-ng-data. Building from CMUDict (BSD-2-Clause-style) keeps the app GPL-free.
 */
object CmudictLexicon {
    private val VOWELS =
        mapOf(
            "AA" to "ɑː",
            "AE" to "æ",
            "AH" to "ʌ",
            "AO" to "ɔː",
            "AW" to "aʊ",
            "AY" to "aɪ",
            "EH" to "ɛ",
            "ER" to "ɜː",
            "EY" to "eɪ",
            "IH" to "ɪ",
            "IY" to "iː",
            "OW" to "oʊ",
            "OY" to "ɔɪ",
            "UH" to "ʊ",
            "UW" to "uː",
        )

    /** Unstressed reductions. */
    private val UNSTRESSED = mapOf("AH" to "ə", "ER" to "ɚ", "IY" to "i", "IH" to "ɪ", "UW" to "u", "AA" to "ɑ", "AO" to "ɔ")

    private val CONSONANTS =
        mapOf(
            "B" to "b",
            "CH" to "tʃ",
            "D" to "d",
            "DH" to "ð",
            "F" to "f",
            "G" to "ɡ",
            "HH" to "h",
            "JH" to "dʒ",
            "K" to "k",
            "L" to "l",
            "M" to "m",
            "N" to "n",
            "NG" to "ŋ",
            "P" to "p",
            "R" to "ɹ",
            "S" to "s",
            "SH" to "ʃ",
            "T" to "t",
            "TH" to "θ",
            "V" to "v",
            "W" to "w",
            "Y" to "j",
            "Z" to "z",
            "ZH" to "ʒ",
        )

    private val PHONE = Regex("([A-Z]+)([012])?")
    private val VARIANT = Regex("\\(\\d+\\)$")

    /** Space-separated IPA tokens for ARPAbet [phones], or null if one is unknown. */
    fun toIpa(phones: List<String>): String? {
        val out = mutableListOf<String>()
        for (p in phones) {
            val m = PHONE.matchEntire(p) ?: return null
            val base = m.groupValues[1]
            val stress = m.groupValues[2]
            val vowel = VOWELS[base]
            if (vowel != null) {
                when (stress) {
                    "1" -> out += "ˈ"
                    "2" -> out += "ˌ"
                }
                val ipa = if (stress == "0") UNSTRESSED[base] ?: vowel else vowel
                ipa.codePoints().forEach { out += String(Character.toChars(it)) }
            } else {
                val c = CONSONANTS[base] ?: return null
                c.codePoints().forEach { out += String(Character.toChars(it)) }
            }
        }
        return out.joinToString(" ").takeIf { it.isNotEmpty() }
    }

    /** One lexicon line for a cmudict line, or null for comments, blanks and bad lines. Variants keep the word. */
    fun convertLine(line: String): Pair<String, String>? {
        val body = line.substringBefore('#').trim()
        if (body.isEmpty()) return null
        val parts = body.split(Regex("\\s+"))
        if (parts.size < 2) return null
        val word = parts[0].replace(VARIANT, "").lowercase()
        val ipa = toIpa(parts.drop(1)) ?: return null
        return word to ipa
    }

    /** Writes the lexicon (first pronunciation per word) and returns the number of words. */
    fun build(
        input: BufferedReader,
        out: Writer,
    ): Int {
        val seen = HashSet<String>()
        out.write("# Generated on device from the CMU Pronouncing Dictionary (BSD-2-Clause-style licence)\n")
        input.lineSequence().forEach { line ->
            val (word, ipa) = convertLine(line) ?: return@forEach
            if (seen.add(word)) out.write("$word || $ipa\n")
        }
        return seen.size
    }
}
