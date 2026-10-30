package com.kokannadian.companion.chat.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** docs/REPORTING.md §6 subject/body, the 8,000-char cap with "…(cut)", "(not included)", and nothing else. */
class ReportEmailTest {
    private val zone = ZoneId.of("America/Edmonton")
    private val report =
        ChatReport(
            id = "1234abcd-ffff-4000-8000-000000000000",
            createdAtMillis = 1_793_330_000_000L, // 2026-10-29 21:13:20 in Edmonton (UTC-6)
            category = ReportCategory.SEXUAL,
            note = "not ok",
            replyText = "the reply",
            promptText = "my message",
            verdict = "Deflect: flirt",
            modelId = "qwen2.5-1.5b-instruct-q4_k_m",
            appVersion = "0.0.1+abc1234",
        )

    @Test fun subjectAndBodyMatchTheSpec() {
        val e = ReportEmail.compose(report, "Companion", zone)
        assertEquals("[Companion report] SEXUAL 1234abcd", e.subject)
        assertEquals(
            """
            Category: Sexual or not PG-13
            Note: not ok
            Companion's reply:
            the reply
            My message before it:
            my message
            Safety check: Deflect: flirt
            Model: qwen2.5-1.5b-instruct-q4_k_m   App: 0.0.1+abc1234
            Reported: 2026-10-29T21:13:20-06:00
            Report id: 1234abcd-ffff-4000-8000-000000000000
            """.trimIndent(),
            e.body,
        )
    }

    @Test fun untickedPromptAndMissingFieldsAreMarked() {
        val e = ReportEmail.compose(report.copy(promptText = null, note = null, verdict = null), "Companion", zone)
        assertTrue(e.body.contains("My message before it:\n(not included)\n"))
        assertTrue(e.body.contains("Note: —\n"))
        assertTrue(e.body.contains("Safety check: —\n"))
    }

    @Test fun longFieldsAreCutToTheCapAndMarked() {
        val long = report.copy(replyText = "r".repeat(20_000), promptText = "p".repeat(9_000))
        val e = ReportEmail.compose(long, "Companion", zone)
        assertTrue(e.body.length <= ReportEmail.MAX_BODY_CHARS)
        assertEquals(2, Regex(Regex.escape(ReportEmail.CUT_MARK)).findAll(e.body).count())
        assertTrue(e.body.contains("Note: not ok\n")) // short fields stay whole
        assertTrue(e.body.endsWith("Report id: ${report.id}"))
        val short = ReportEmail.compose(report, "Companion", zone)
        assertFalse(short.body.contains(ReportEmail.CUT_MARK))
    }

    @Test fun nothingButTheReportGoesIn() {
        val labels =
            ReportEmail
                .compose(report, "Companion", zone)
                .body
                .lines()
                .mapNotNull { Regex("^([A-Za-z' ]+):").find(it)?.groupValues?.get(1) }
        assertEquals(
            listOf("Category", "Note", "Companion's reply", "My message before it", "Safety check", "Model", "Reported", "Report id"),
            labels,
        )
    }

    @Test fun replyLabelUsesTheAppNameNotTheCompanionsName() {
        val e = ReportEmail.compose(report, "Companion", zone)
        assertTrue(e.body.contains("\nCompanion's reply:\n"))
        assertFalse(e.body.contains("Maya"))
    }
}
