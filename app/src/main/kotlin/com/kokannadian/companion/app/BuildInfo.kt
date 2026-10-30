package com.kokannadian.companion.app

import com.kokannadian.companion.chat.Persona

/** Formats the small "About" line shown under the chat input. Pure, so it is unit-tested on the JVM. */
object BuildInfo {
    private val ISO_UTC = Regex("""^(\d{4}-\d{2}-\d{2})T(\d{2}:\d{2})(:\d{2})?Z$""")

    /** e.g. "Companion 0.0.1+abc1234 · built 2026-10-29 19:30 UTC". Unparseable times are shown as-is. */
    fun aboutLine(
        versionName: String,
        buildTimeIsoUtc: String,
        appName: String = Persona.NAME,
    ): String {
        val m = ISO_UTC.matchEntire(buildTimeIsoUtc)
        val time = if (m != null) "${m.groupValues[1]} ${m.groupValues[2]} UTC" else buildTimeIsoUtc
        return "$appName $versionName · built $time"
    }
}
