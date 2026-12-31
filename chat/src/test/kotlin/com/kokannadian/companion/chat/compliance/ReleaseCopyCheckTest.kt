package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Release-copy guard: no user-visible string may make an overclaim that docs/IN-APP-COPY-AUDIT.md found False or Unclear.
 *
 * Scans (1) every `<string>`, `<plurals><item>` and `<string-array><item>` value in every module's
 * `src/<sourceSet>/res/values*` `strings*.xml`, and (2) the string literals of the hard-coded copy files in
 * [COPY_FILES] (comments are skipped; literals joined with `+` are checked as one string).
 *
 * Fixing copy: remove the phrase and delete its [KNOWN_PENDING] entry; the test fails until both are done.
 * Lives in :chat next to StoreComplianceTest, which already reads other modules' copy through `../`.
 */
class ReleaseCopyCheckTest {
    /** A banned phrase. [aiClaim] phrases are allowed only when BuildConfig.ALLOW_AI_CLAIMS is on (chat-native build). */
    data class Banned(
        val id: String,
        val regex: Regex,
        val aiClaim: Boolean = false,
    )

    /** One overclaim already on `main`, waiting for its owner. Tied to an audit row; must disappear when fixed. */
    data class Pending(
        val bannedId: String,
        val file: String,
        val auditRow: String,
        val owner: String,
    )

    companion object {
        private fun phrase(
            text: String,
            aiClaim: Boolean = false,
        ) = Banned(text, Regex("""\b${Regex.escape(text)}\b""", RegexOption.IGNORE_CASE), aiClaim)

        // ============================================================================================================
        // BANNED OVERCLAIMS. Source: docs/IN-APP-COPY-AUDIT.md (False / Unclear rows, §8 and §10). Case-insensitive,
        // whole words. Add a phrase here when the audit finds a new one; never weaken one to make copy pass.
        // ============================================================================================================
        val BANNED: List<Banned> =
            listOf(
                // AI claims: true only with the native model (release builds); builds without it still use EchoLlmBackend.
                phrase("on-device AI", aiClaim = true),
                phrase("runs on your phone", aiClaim = true),
                // Calendar: ACTION_INSERT only opens the calendar app; nothing is saved until the user taps Save (§5).
                phrase("Booked"),
                Banned("Added to your calendar", Regex("""\badded\b[^.!?\n]{0,60}?\bto your calendar\b""", RegexOption.IGNORE_CASE)),
                phrase("is on your calendar"),
                // Privacy: per Companion Lead, 2026-10-30, it goes or becomes literal ("Notes stay on this phone") (§1).
                phrase("Your secrets are safe"),
                // Push-to-talk title is hard-coded to one companion (§3).
                phrase("Talk to Maya"),
                // Timers are the clock app's, not this app's notifications (§5).
                phrase("reminders and timers reach you"),
                // The chat mic is tap to start / tap Done, not hold (§6).
                phrase("only on while you hold it"),
                // "She/her" for every companion, including Kai and Rowan (§3).
                phrase("talk to her"),
                phrase("Read her chat replies"),
                phrase("stop her"),
                phrase("bring her back"),
                phrase("She never listens"),
                phrase("Long-press her"),
                phrase("she's on your home screen"),
                phrase("she stays off"),
                // An unresolved template placeholder such as "Unlock {{app_name}}" (Settings showed it until this check).
                Banned("unresolved {{placeholder}}", Regex("""\{\{""")),
                // Per Companion Lead, 2026-10-30: it must say where the history stays (§4).
                Banned(
                    "your chat history stays (no place)",
                    Regex("""\byour chat history stays\b(?!\s+(?:on|in)\b)""", RegexOption.IGNORE_CASE),
                ),
                // Network, per Companion Lead, 2026-10-30: false per docs/LISTING.md "Every network use" (voice downloads,
                // opt-in online speech recognition, Play Billing, emailed reports). "runs on your device" stays allowed (#126).
                Banned(
                    "never needs internet",
                    Regex("""\bnever needs? (?:the |an )?internet\b""", RegexOption.IGNORE_CASE),
                ),
                Banned(
                    "fully offline",
                    Regex("""\b(?:fully|completely|entirely|totally)\s+offline\b""", RegexOption.IGNORE_CASE),
                ),
                Banned(
                    "nothing leaves your phone",
                    Regex("""\bnothing (?:ever )?leaves (?:your|this|the) (?:phone|device)\b""", RegexOption.IGNORE_CASE),
                ),
                // Per Companion Lead, 2026-10-30: false (emailed reports, opt-in online speech recognition, actions handed to
                // other apps). strings_model.xml's model_prompt_body said "nothing you type is sent anywhere" until this check.
                Banned(
                    "nothing you type is sent",
                    Regex("""\bnothing you (?:type|write) (?:is (?:ever )?sent|(?:ever )?(?:leaves|goes))\b""", RegexOption.IGNORE_CASE),
                ),
                Banned(
                    "what you type never leaves",
                    Regex("""\bwhat you (?:type|write) (?:never|is never) (?:leaves|sent|goes)\b""", RegexOption.IGNORE_CASE),
                ),
            )

        /**
         * TEMPORARY: overclaims on `main` @ f819e79 that other teams own. This list may only shrink: each entry must
         * still match, so a fix fails the test until its entry is deleted here too. (#108, companion copy, fixed the
         * Android overlay/push-to-talk/permission entries; #126's ToolOutcome persona lines fixed the 4
         * Persona entries: the calendar line is "opened… ready for you to save", the note line no longer says secrets;
         * #123, neutral voice settings copy, fixed the 3 Voice entries.)
         */
        val KNOWN_PENDING: List<Pending> =
            listOf(
                Pending("your chat history stays (no place)", "OnboardingContent.kt", "§4 OnboardingContent.kt:52", "Android"),
                // The same sentence, moved unchanged into resources by the French first-run pass (2026-12-24).
                Pending("your chat history stays (no place)", "strings_first_run.xml", "§4 OnboardingContent.kt:52", "Android"),
            )

        /** Hard-coded user-visible copy (paths from the repo root). A missing file fails the test, so renames are seen. */
        val COPY_FILES: List<String> =
            listOf(
                "chat/src/main/kotlin/com/kokannadian/companion/chat/persona/PersonaLines.kt",
                "chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/ComplianceCopy.kt",
                "chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AiHonesty.kt",
                "chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/SafetyProtocol.kt",
                "app/src/main/kotlin/com/kokannadian/companion/app/overlay/OverlayCopy.kt",
                "app/src/main/kotlin/com/kokannadian/companion/app/permissions/PermissionCopy.kt",
                "app/src/main/kotlin/com/kokannadian/companion/app/onboarding/OnboardingContent.kt",
                "app/src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkSession.kt",
                "voice/src/main/kotlin/com/kokannadian/companion/voice/settings/VoiceSettingsSection.kt",
            )

        /**
         * Copy shown only in builds with the native model compiled in (`BuildConfig.CHAT_NATIVE`, every release build),
         * where the on-device model is what answers: [Banned.aiClaim] phrases are true there whatever ALLOW_AI_CLAIMS
         * says. Each file must say so in its header ([NATIVE_ONLY_MARKER]); the non-AI phrases are still banned in it.
         */
        val NATIVE_ONLY_COPY: Set<String> = setOf("app/src/main/res/values/strings_model.xml")
        const val NATIVE_ONLY_MARKER = "Shown only in builds with the native model (BuildConfig.CHAT_NATIVE)"

        private val SKIP_DIRS = setOf(".git", ".gradle", "build", ".verify-build", "node_modules", ".cxx")
        private val STRINGS_XML = Regex("""/src/[^/]+/res/values[^/]*/strings[^/]*\.xml$""")
    }

    /** A user-visible text and where it came from. */
    data class Copy(
        val file: File,
        val line: Int,
        val text: String,
    )

    private val root = File("..").canonicalFile

    private fun stringsXmlFiles(): List<File> =
        root
            .walkTopDown()
            .onEnter { it.name !in SKIP_DIRS }
            .filter { it.isFile && STRINGS_XML.containsMatchIn(it.invariantSeparatorsPath) }
            .toList()

    private fun xmlCopy(file: File): List<Copy> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val lines = file.readLines()
        val out = mutableListOf<Copy>()
        for (tag in listOf("string", "item")) {
            val nodes = doc.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as Element
                val name = e.getAttribute("name").ifEmpty { (e.parentNode as Element).getAttribute("name") }
                val line = lines.indexOfFirst { it.contains("\"$name\"") } + 1
                out += Copy(file, line, e.textContent.replace("\\'", "'").replace("\\\"", "\""))
            }
        }
        return out
    }

    /** Kotlin string literals (skipping comments and `${…}` code), with `"a" + "b"` chains joined into one text. */
    fun kotlinCopy(
        file: File,
        src: String = file.readText(),
    ): List<Copy> {
        data class Lit(
            val start: Int,
            val end: Int,
            val text: String,
        )
        val lits = mutableListOf<Lit>()
        var i = 0

        fun readString(): Lit {
            val start = i
            val raw = src.startsWith("\"\"\"", i)
            i += if (raw) 3 else 1
            val sb = StringBuilder()
            while (i < src.length) {
                if (raw && src.startsWith("\"\"\"", i)) {
                    i += 3
                    break
                }
                val c = src[i]
                if (!raw && c == '"') {
                    i++
                    break
                }
                if (!raw && c == '\\' && i + 1 < src.length) {
                    sb.append(if (src[i + 1] == 'n') '\n' else src[i + 1])
                    i += 2
                    continue
                }
                if (c == '$' && src.startsWith("\${", i)) { // template code: skip to the matching brace
                    var depth = 0
                    while (i < src.length) {
                        when (src[i]) {
                            '{' -> depth++
                            '}' -> if (--depth == 0) break
                            '"' -> if (depth > 0) readString().also { i-- }
                        }
                        i++
                    }
                    i++
                    sb.append("\$x")
                    continue
                }
                sb.append(c)
                i++
            }
            return Lit(start, i, sb.toString())
        }

        while (i < src.length) {
            when {
                src.startsWith("//", i) -> i = src.indexOf('\n', i).let { if (it < 0) src.length else it }
                src.startsWith("/*", i) -> i = src.indexOf("*/", i + 2).let { if (it < 0) src.length else it + 2 }
                src[i] == '\'' -> i = src.indexOf('\'', i + if (src.startsWith("'\\", i)) 3 else 2) + 1
                src[i] == '"' -> lits += readString()
                else -> i++
            }
        }
        val out = mutableListOf<Copy>()
        var k = 0
        while (k < lits.size) {
            val first = lits[k]
            val sb = StringBuilder(first.text)
            while (k + 1 < lits.size && src.substring(lits[k].end, lits[k + 1].start).isBlankPlus()) {
                sb.append(lits[++k].text)
            }
            out += Copy(file, src.substring(0, first.start).count { it == '\n' } + 1, sb.toString())
            k++
        }
        return out
    }

    private fun String.isBlankPlus() = trim() == "+"

    private fun allCopy(): List<Copy> = stringsXmlFiles().flatMap(::xmlCopy) + COPY_FILES.map { File(root, it) }.flatMap { kotlinCopy(it) }

    private data class Hit(
        val banned: Banned,
        val copy: Copy,
    )

    private fun nativeOnly(c: Copy) =
        c.file.canonicalFile
            .relativeToOrNull(root)
            ?.invariantSeparatorsPath in NATIVE_ONLY_COPY

    private fun hits(copy: List<Copy>): List<Hit> =
        copy.flatMap { c ->
            val aiAllowed = BuildConfig.ALLOW_AI_CLAIMS || nativeOnly(c)
            BANNED.filter { !(it.aiClaim && aiAllowed) && it.regex.containsMatchIn(c.text) }.map { Hit(it, c) }
        }

    @Test fun `native only copy files exist and say they are native only`() {
        NATIVE_ONLY_COPY.forEach {
            val f = File(root, it)
            assertTrue("native-only copy file moved or renamed: $it", f.isFile)
            assertTrue("$it must say it is shown only with the native model", f.readText().contains(NATIVE_ONLY_MARKER))
        }
        // Still banned there: everything that is not an AI claim.
        assertEquals(1, hits(listOf(Copy(File(root, NATIVE_ONLY_COPY.first()), 1, "Booked: lunch"))).size)
        assertEquals(0, hits(listOf(Copy(File(root, NATIVE_ONLY_COPY.first()), 1, "It then runs on your phone."))).size)
    }

    @Test fun `no banned overclaim in strings xml or hard coded copy except known pending`() {
        val found = hits(allCopy())
        val pendingKeys = KNOWN_PENDING.map { it.bannedId to it.file }.toSet()
        val newOnes = found.filter { (it.banned.id to it.copy.file.name) !in pendingKeys }
        if (newOnes.isNotEmpty()) {
            fail(
                "Banned overclaim(s) in user-visible copy (docs/IN-APP-COPY-AUDIT.md §10):\n" +
                    newOnes.joinToString("\n") {
                        "  ${it.copy.file.relativeTo(root)}:${it.copy.line} \"${it.banned.id}\" in: ${it.copy.text.take(120)}"
                    },
            )
        }
        val foundKeys = found.map { it.banned.id to it.copy.file.name }.toSet()
        val fixed = KNOWN_PENDING.filter { (it.bannedId to it.file) !in foundKeys }
        if (fixed.isNotEmpty()) {
            fail(
                "Fixed, so delete from KNOWN_PENDING in ReleaseCopyCheckTest:\n" +
                    fixed.joinToString("\n") { "  ${it.bannedId} in ${it.file} (${it.auditRow}, ${it.owner})" },
            )
        }
    }

    @Test fun `known pending entries name a banned phrase a scanned file and an owner`() {
        val ids = BANNED.map { it.id }.toSet()
        val files = COPY_FILES.map { File(it).name }.toSet() + stringsXmlFiles().map { it.name }
        KNOWN_PENDING.forEach {
            assertTrue("unknown phrase: ${it.bannedId}", it.bannedId in ids)
            assertTrue("not scanned: ${it.file}", it.file in files)
            assertTrue("no owner: $it", it.owner in setOf("Persona", "Android", "Voice", "Store", "Art"))
            assertFalse("AI claims are handled by the flag, not KNOWN_PENDING: $it", BANNED.first { b -> b.id == it.bannedId }.aiClaim)
        }
        assertEquals("duplicate entries", KNOWN_PENDING.size, KNOWN_PENDING.map { it.bannedId to it.file }.toSet().size)
    }

    @Test fun `scanner covers every module strings xml including french and every copy file`() {
        val xml = stringsXmlFiles().map { it.relativeTo(root).invariantSeparatorsPath }
        listOf(
            "app/src/main/res/values/strings.xml",
            "app/src/main/res/values/strings_overlay.xml",
            "app/src/main/res/values-fr/strings_crisis.xml",
            "actions/src/main/res/values/strings.xml",
            "licensing/src/main/res/values/strings.xml",
        ).forEach { assertTrue("not scanned: $it (found $xml)", it in xml) }
        COPY_FILES.forEach { assertTrue("copy file moved or renamed: $it", File(root, it).isFile) }
        assertTrue(xmlCopy(File(root, "app/src/main/res/values/strings.xml")).any { it.text.contains("not a person") })
    }

    @Test fun `matching is case insensitive on word boundaries`() {
        val booked = BANNED.first { it.id == "Booked" }.regex
        assertTrue(booked.containsMatchIn("BOOKED: lunch"))
        assertFalse(booked.containsMatchIn("The table is overbooked"))
        val added = BANNED.first { it.id == "Added to your calendar" }.regex
        assertTrue(added.containsMatchIn("Added \"Lunch\" to your calendar, today."))
        assertFalse(added.containsMatchIn("Added it. Open to your calendar later"))
        val history = BANNED.first { it.id.startsWith("your chat history stays") }.regex
        assertTrue(history.containsMatchIn("and your chat history stays. Everyone"))
        assertFalse(history.containsMatchIn("and your chat history stays on this phone"))
        assertTrue(BANNED.first { it.id == "on-device AI" }.regex.containsMatchIn("An On-Device AI friend"))
        val placeholder = BANNED.first { it.id == "unresolved {{placeholder}}" }.regex
        assertTrue(placeholder.containsMatchIn("Unlock {{app_name}}"))
        assertFalse(placeholder.containsMatchIn("Unlock %1\$s on {app}"))
        val network =
            listOf("never needs internet", "fully offline", "nothing leaves your phone").map { id -> BANNED.first { it.id == id }.regex }
        listOf("It never needs the internet", "Works fully offline", "Completely offline!", "Nothing ever leaves your device")
            .forEach { text -> assertTrue(text, network.any { it.containsMatchIn(text) }) }
        listOf("Chat runs on your device", "The crisis card works offline", "Notes stay on your phone")
            .forEach { text -> assertFalse(text, network.any { it.containsMatchIn(text) }) }
        val typed = listOf("nothing you type is sent", "what you type never leaves").map { id -> BANNED.first { it.id == id }.regex }
        listOf(
            "It then runs on your phone, and nothing you type is sent anywhere.",
            "Nothing you type leaves your phone",
            "nothing you type goes anywhere",
            "Nothing you type ever leaves the app",
            "Nothing you write is ever sent",
            "What you type never leaves your phone",
            "What you write is never sent",
        ).forEach { text -> assertTrue(text, typed.any { it.containsMatchIn(text) }) }
        listOf(
            "Your chats are then answered on your phone, not by a server.",
            "Type what you want, and nothing is saved",
            "What you type stays in the box until Maya is ready",
        ).forEach { text -> assertFalse(text, typed.any { it.containsMatchIn(text) }) }
    }

    @Test fun `model prompt body no longer says nothing you type is sent`() {
        val file = File(root, "app/src/main/res/values/strings_model.xml")
        val line = file.readLines().indexOfFirst { it.contains("\"model_prompt_body\"") } + 1
        val body = xmlCopy(file).single { it.line == line }
        assertEquals(emptyList<String>(), hits(listOf(body)).map { it.banned.id })
        val old = Copy(file, line, "From Hugging Face. It then runs on your phone, and nothing you type is sent anywhere.")
        assertEquals(listOf("nothing you type is sent"), hits(listOf(old)).map { it.banned.id })
    }

    @Test fun `kotlin scan joins plus chains and skips comments and template code`() {
        val src =
            """
            // "Booked" in a comment
            /* "is on your calendar" */
            val a = "Your secrets " +
                "are safe with me"
            val b = "Hi ${'$'}{names["x"]} there"
            val c = 'x'
            """.trimIndent()
        val texts = kotlinCopy(File("x.kt"), src).map { it.text }
        assertEquals(listOf("Your secrets are safe with me", "Hi \$x there"), texts)
    }

    @Test fun `ai claims follow the build flag`() {
        val aiHit = hits(listOf(Copy(File("x.xml"), 1, "Your on-device AI friend")))
        assertEquals(if (BuildConfig.ALLOW_AI_CLAIMS) 0 else 1, aiHit.size)
        assertEquals(1, hits(listOf(Copy(File("x.xml"), 1, "Booked: lunch"))).size) // never allowed
    }
}
