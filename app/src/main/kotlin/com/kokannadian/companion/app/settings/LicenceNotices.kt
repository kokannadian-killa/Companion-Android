package com.kokannadian.companion.app.settings

import java.io.Reader

/** One row of `assets/licences/index.tsv`: a third-party component and the licence texts shipped for it. */
data class LicenceNotice(
    val id: String,
    val name: String,
    val version: String,
    val usedFor: String,
    val licence: String,
    /** File names under `assets/licences/texts/`, shown in this order. */
    val texts: List<String>,
    val sourceUrl: String,
    /** Maven `group:artifact` patterns (`*` wildcard) or `model:`/`voice:`/`data:`/`native:` ids this row covers. */
    val covers: List<String>,
) {
    fun covers(coordinate: String): Boolean = covers.any { matches(it, coordinate) }

    private fun matches(
        pattern: String,
        value: String,
    ): Boolean = Regex(pattern.split("*").joinToString(".*") { Regex.escape(it) }).matches(value)
}

/**
 * The curated third-party notice list (checked in, no licence-report plugin, no network). Texts are bundled as
 * assets so the Licences screen works offline. LicenceNoticesTest keeps it complete against the release runtime
 * classpath, the version catalog, the chat models and the Piper voices.
 */
object LicenceNotices {
    const val INDEX_ASSET = "licences/index.tsv"
    const val TEXTS_DIR = "licences/texts"

    fun parse(reader: Reader): List<LicenceNotice> =
        reader.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val c = line.split('\t')
            require(c.size == 8) { "index.tsv: expected 8 tab-separated columns, got ${c.size}: $line" }
            LicenceNotice(
                id = c[0],
                name = c[1],
                version = c[2],
                usedFor = c[3],
                licence = c[4],
                texts = c[5].split(';').map(String::trim).filter(String::isNotEmpty),
                sourceUrl = c[6],
                covers = c[7].split(',').map(String::trim).filter(String::isNotEmpty),
            )
        }
}
