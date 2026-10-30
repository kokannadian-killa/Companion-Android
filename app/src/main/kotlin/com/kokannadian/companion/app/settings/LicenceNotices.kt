package com.kokannadian.companion.app.settings

import com.kokannadian.companion.chat.compliance.ChatBackendKind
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

    /**
     * Notices that Google libraries carry in their own third_party_licenses files (Play Billing, Play services,
     * transport), generated at build time into play release builds only (app/build.gradle.kts, "Notices bundled inside
     * Google libraries"). Same columns as [INDEX_ASSET]; absent from builds without those libraries.
     */
    const val BUNDLED_INDEX_ASSET = "licences/bundled/index.tsv"
    const val BUNDLED_TEXTS_DIR = "licences/bundled/texts"

    /** "Used for" of the chat-model rows (`model:` ids) in a build without the native model: nothing is downloaded. */
    const val MODEL_UNUSED_PLACEHOLDER = "Chat model, not downloaded or used in this test build (chat replies are a placeholder)"

    /**
     * [notices] as shown for [kind]: unchanged for [ChatBackendKind.ON_DEVICE_MODEL] (every release build); for
     * [ChatBackendKind.PLACEHOLDER] the chat-model rows say [MODEL_UNUSED_PLACEHOLDER] instead of "downloaded on first
     * use" (docs/IN-APP-COPY-AUDIT.md). The rows stay listed: the licence texts are bundled either way.
     */
    fun forBackend(
        notices: List<LicenceNotice>,
        kind: ChatBackendKind,
    ): List<LicenceNotice> =
        if (kind == ChatBackendKind.ON_DEVICE_MODEL) {
            notices
        } else {
            notices.map { n -> if (n.covers.any { it.startsWith("model:") }) n.copy(usedFor = MODEL_UNUSED_PLACEHOLDER) else n }
        }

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
