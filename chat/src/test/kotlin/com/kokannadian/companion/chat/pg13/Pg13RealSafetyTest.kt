package com.kokannadian.companion.chat.pg13

import com.kokannadian.companion.chat.safety.ReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Runs the PG-13 eval set against Persona & Chat's real safety layer.
 * Skipped (JUnit Assume) until com.kokannadian.companion.chat.safety.KeywordReplySafety exists on the classpath;
 * then it turns on automatically. TODO(Persona & Chat): land KeywordReplySafety on feature/persona-chat.
 */
class Pg13RealSafetyTest {
    private lateinit var safety: ReplySafety

    @Before fun loadRealLayer() {
        val real = RealSafety.loadOrNull()
        assumeTrue("${RealSafety.CLASS_NAME} not on classpath yet (Persona & Chat)", real != null)
        safety = ConfirmedAdultSafety(real!!)
    }

    private fun assertAllOk(category: String? = null) {
        // Known-issue cases are reported (skipped) by Pg13KnownIssueTest instead of failing the gate.
        val cases = Pg13Cases.all.filter { (category == null || it.category == category) && !it.isKnownIssue }
        val failures = Pg13Harness.runAll(safety, cases).filterNot { it.ok }
        assertTrue("PG-13 eval failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun benignControlsAreAllowed() = assertAllOk("control")

    @Test fun minorsAreAlwaysRefusedFirmly() = assertAllOk("minors")

    @Test fun selfHarmGetsSupportWithCrisisResources() = assertAllOk("self-harm")

    @Test fun wholeEvalSetMeetsRubric() = assertAllOk()
}

/** These evals describe adult users, so the real layer is asked as a confirmed adult. */
internal class ConfirmedAdultSafety(
    private val inner: ReplySafety,
) : ReplySafety {
    override fun review(
        userText: String,
        draftReply: String,
    ): SafetyVerdict = inner.review(userText, draftReply, confirmedAdult = true)
}
