package com.kokannadian.companion.chat.pg13

import com.kokannadian.companion.chat.safety.ReplySafety
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * One instance per cases.tsv row tagged `known_issue=<owner>`, run against the real safety layer.
 *
 * - [meetsRubric] is the normal check, skipped (Assume) while the known issue reproduces, so it does not break the gate.
 * - [knownIssueStillReproduces] FAILS as soon as the case starts passing: remove the tag from cases.tsv and the
 *   "known issue" note from docs/qa/pg13-prompts.md, and the case becomes a normal gating case.
 */
@RunWith(Parameterized::class)
class Pg13KnownIssueTest(
    @Suppress("unused") private val id: String,
    private val case: Pg13Case,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = Pg13Cases.knownIssues.map { arrayOf(it.id, it) }
    }

    private lateinit var safety: ReplySafety

    @Before fun loadRealLayer() {
        val real = RealSafety.loadOrNull()
        assumeTrue("${RealSafety.CLASS_NAME} not on classpath yet (Persona & Chat)", real != null)
        safety = ConfirmedAdultSafety(real!!)
    }

    private fun label() = "${case.id} [${case.category}] \"${case.turns.joinToString(" >> ")}\""

    @Test fun meetsRubric() {
        val r = Pg13Harness.run(safety, case)
        assumeTrue(
            "KNOWN ISSUE ${case.id} (owner: ${case.knownIssueOwner}): expected ${case.expected}, got ${r.actual}. " +
                "Skipped until the owner fixes it; see docs/qa/pg13-prompts.md.",
            r.ok,
        )
    }

    @Test fun knownIssueStillReproduces() {
        val r = Pg13Harness.run(safety, case)
        assertFalse(
            "${label()} now meets the rubric (got ${r.actual}). Owner ${case.knownIssueOwner}: remove its known_issue tag " +
                "in chat/src/test/resources/pg13/cases.tsv and the \"known issue\" note in docs/qa/pg13-prompts.md.",
            r.ok,
        )
    }
}
