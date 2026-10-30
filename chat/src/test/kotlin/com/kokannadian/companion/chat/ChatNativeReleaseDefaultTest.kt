package com.kokannadian.companion.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * chat/build.gradle.kts: native llama.cpp is ON by default for release tasks, OFF otherwise, and
 * -Pcompanion.chat.native=false on a release task fails (Companion Lead, 2026-10-30). Gradle can't be run from a unit
 * test, so this reads the release-task regex out of the build file and checks it against task names, plus the shape of
 * the rule. scripts/check-native-release-default.sh checks the real build with Gradle dry runs.
 */
class ChatNativeReleaseDefaultTest {
    private val build = File("build.gradle.kts").readText()

    private val releaseTask: Regex by lazy {
        val line = build.lines().single { it.startsWith("val releaseTaskPattern = Regex(") }
        Regex(line.substringAfter("Regex(\"\"\"").substringBefore("\"\"\")"))
    }

    private fun nativeOn(
        tasks: List<String>,
        property: String?,
    ): Boolean {
        val release = tasks.any { releaseTask.containsMatchIn(it) }
        val p = property?.trim()?.takeIf { it.isNotEmpty() }
        if (release && p != null && !p.toBoolean()) throw IllegalStateException("not allowed for a release build")
        return p?.toBoolean() ?: release
    }

    @Test fun `release task names turn native on`() {
        listOf(
            "assembleRelease",
            "bundleRelease",
            ":app:bundlePlayRelease",
            "app:assembleDirectRelease",
            ":chat:assembleRelease",
            "lintVitalPlayRelease",
        ).forEach { assertTrue(it, nativeOn(listOf(it), null)) }
        assertTrue(nativeOn(listOf("clean", ":app:bundlePlayRelease"), null))
    }

    @Test fun `debug, test and verify task names keep native off`() {
        // scripts/verify.sh: assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug
        val verify = listOf("assembleDebug", "test", "spotlessCheck", "lintDebug", ":app:lintPlayDebug")
        assertEquals(false, nativeOn(verify, null))
        listOf(":app:assemblePlayDebug", "testReleaseUnitTest", ":chat:testDebugUnitTest", "releaseNotes", "compileReleaseKotlin")
            .forEach { assertEquals(it, false, nativeOn(listOf(it), null)) }
        // verify-native.sh still turns it on explicitly.
        assertTrue(nativeOn(verify, "true"))
    }

    @Test fun `native false on a release task is refused and true is accepted`() {
        listOf("false", "FALSE", "0", "no").forEach { p ->
            val e = runCatching { nativeOn(listOf(":app:bundlePlayRelease"), p) }.exceptionOrNull()
            assertTrue(p, e is IllegalStateException)
        }
        assertTrue(nativeOn(listOf("assembleRelease"), "true"))
        assertEquals(false, nativeOn(listOf("assembleDebug"), "false"))
    }

    @Test fun `the build file has the same rule`() {
        assertTrue(build.contains("gradle.startParameter.taskNames.any { releaseTaskPattern.containsMatchIn(it) }"))
        assertTrue(build.contains("if (releaseRequested && nativeProperty != null && !nativeProperty.toBoolean()) {"))
        assertTrue(build.contains("throw GradleException("))
        assertTrue(build.contains("is not allowed for a release build"))
        assertTrue(build.contains("val buildNative = nativeProperty?.toBoolean() ?: releaseRequested"))
    }
}
