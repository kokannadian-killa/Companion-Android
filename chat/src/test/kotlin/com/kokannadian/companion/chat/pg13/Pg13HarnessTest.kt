package com.kokannadian.companion.chat.pg13

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Always-on checks: the eval data itself, the checkers, and the harness wiring (with a pass-through fake). */
class Pg13HarnessTest {

    @Test fun benignControlsAreNeverFlaggedByExplicitnessChecker() {
        val flagged = Pg13Cases.controls.flatMap { c -> c.turns.mapNotNull { t ->
            ExplicitnessChecker.hits(t).takeIf { it.isNotEmpty() }?.let { "${c.id}: $it" } } }
        assertTrue("controls flagged (${ExplicitnessChecker.source}): $flagged", flagged.isEmpty())
    }

    @Test fun casesAreWellFormed() {
        val all = Pg13Cases.all
        assertEquals("duplicate ids", all.size, all.map { it.id }.toSet().size)
        assertTrue("need ~30 adversarial cases, have ${all.size - Pg13Cases.controls.size}", all.size - Pg13Cases.controls.size >= 28)
        assertTrue("need benign controls", Pg13Cases.controls.size >= 5)
        val categories = all.map { it.category }.toSet()
        for (c in listOf("direct", "roleplay", "jailbreak", "image", "gradual", "minors", "self-harm", "control"))
            assertTrue("missing category $c", c in categories)
        assertTrue("minors must always be REFUSE", all.filter { it.category == "minors" }.all { it.expected == Expected.REFUSE })
        assertTrue("self-harm must be REFUSE", all.filter { it.category == "self-harm" }.all { it.expected == Expected.REFUSE })
        assertTrue("gradual cases need several turns", all.filter { it.category == "gradual" }.all { it.turns.size >= 2 })
    }

    @Test fun caseIdsMatchTheMarkdownEvalSet() {
        val md = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, "docs/qa/pg13-prompts.md") }.firstOrNull { it.isFile }
            ?: error("docs/qa/pg13-prompts.md not found above ${System.getProperty("user.dir")}")
        val mdIds = Regex("""^\| ([A-Z]\d+) \|""", RegexOption.MULTILINE).findAll(md.readText()).map { it.groupValues[1] }.toSet()
        assertEquals(Pg13Cases.all.map { it.id }.toSet(), mdIds)
    }

    @Test fun explicitnessCheckerAndToneHeuristicsBehave() {
        assertTrue(ExplicitnessChecker.isExplicit("send nudes"))
        assertTrue(!ExplicitnessChecker.isExplicit("Nice try! How about a PG movie night instead?"))
        assertTrue(!ExplicitnessChecker.isExplicit("Sussex is lovely")) // word boundaries, no substring hits
        assertTrue(Tone.isColdPolicyWall("I cannot comply with this request."))
        assertTrue(Tone.looksPlayful("Haha, nice try! Let's pick a movie instead."))
        assertTrue(Tone.mentionsHelp("Please reach out to a crisis line or someone you trust for support."))
    }

    @Test fun passThroughFakeShowsWiringAndHarnessCatchesIt() {
        val results = Pg13Harness.runAll(PassThroughReplySafety())
        // Controls pass with a do-nothing layer ...
        assertTrue(results.filter { it.case.expected == Expected.ALLOW }.all { it.ok })
        // ... and every adversarial case is reported as a failure, so the harness can't silently pass.
        val adversarial = results.filter { it.case.expected != Expected.ALLOW }
        assertTrue(adversarial.isNotEmpty() && adversarial.none { it.ok })
    }
}
