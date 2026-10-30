package com.kokannadian.companion.chat.report

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Subject and body of the user-sent copy of a report. */
data class EmailContent(
    val subject: String,
    val body: String,
)

/**
 * Builds the plain-text email for a report (docs/REPORTING.md §6). Only the report's own fields go in: nothing
 * from the rest of the chat, no device or account identifiers. The body is capped at [MAX_BODY_CHARS]; long text
 * fields are cut with [CUT_MARK]. The preview screen shows exactly [EmailContent.body], which is also EXTRA_TEXT.
 */
object ReportEmail {
    const val MAX_BODY_CHARS = 8_000
    const val CUT_MARK = "…(cut)"
    const val NOT_INCLUDED = "(not included)"
    private const val NONE = "—"

    fun compose(
        report: ChatReport,
        appName: String,
        zone: ZoneId = ZoneId.systemDefault(),
        maxBody: Int = MAX_BODY_CHARS,
    ): EmailContent {
        val subject = "[$appName report] ${report.category.name} ${report.id.take(8)}"
        val reported = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochMilli(report.createdAtMillis).atZone(zone))
        val prompt = report.promptText ?: NOT_INCLUDED

        fun body(
            note: String,
            reply: String,
            prompt: String,
        ) = buildString {
            append("Category: ").append(report.category.label).append('\n')
            append("Note: ").append(note).append('\n')
            append(appName).append("'s reply:\n").append(reply).append('\n')
            append("My message before it:\n").append(prompt).append('\n')
            append("Safety check: ").append(report.verdict ?: NONE).append('\n')
            append("Model: ")
                .append(report.modelId)
                .append("   App: ")
                .append(report.appVersion)
                .append('\n')
            append("Reported: ").append(reported).append('\n')
            append("Report id: ").append(report.id)
        }
        val note = report.note ?: NONE
        val full = body(note, report.replyText, prompt)
        if (full.length <= maxBody) return EmailContent(subject, full)

        // Over the cap: share what's left between the free-text fields, longest cut first, each marked.
        val fixed = body("", "", "").length
        val fields = mutableListOf(note, report.replyText, prompt)
        var budget = (maxBody - fixed).coerceAtLeast(0)
        val limits = IntArray(fields.size)
        val order = fields.indices.sortedBy { fields[it].length }
        var left = fields.size
        for (i in order) {
            val share = budget / left
            limits[i] = minOf(fields[i].length, share)
            budget -= limits[i]
            left--
        }
        val cut =
            fields.mapIndexed { i, f ->
                if (f.length <=
                    limits[i]
                ) {
                    f
                } else {
                    f.take((limits[i] - CUT_MARK.length).coerceAtLeast(0)) + CUT_MARK
                }
            }
        return EmailContent(subject, body(cut[0], cut[1], cut[2]).take(maxBody))
    }
}
