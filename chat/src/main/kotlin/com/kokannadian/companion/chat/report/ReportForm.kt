package com.kokannadian.companion.chat.report

/**
 * The report sheet's rules (docs/REPORTING.md §5.2), kept pure so they are JVM-tested: a reason is required,
 * "Something else" and a general report (no reply attached) need a note, and the note is capped at 500 chars.
 */
data class ReportForm(
    val replyText: String,
    val promptText: String?,
    val category: ReportCategory? = null,
    val note: String = "",
    /** "Include my message before this reply": ticked by default. */
    val includePrompt: Boolean = true,
    /** "Hide this reply in the chat": unticked by default. */
    val hideReply: Boolean = false,
) {
    val noteRequired: Boolean get() = category?.requiresNote == true || replyText.isEmpty()

    val canSave: Boolean get() = category != null && (!noteRequired || note.isNotBlank())

    fun withNote(text: String) = copy(note = text.take(ChatReport.MAX_NOTE_CHARS))

    /** Null until [canSave]. */
    fun toReport(
        id: String,
        createdAtMillis: Long,
        context: ReplyContext,
        appVersion: String,
    ): ChatReport? {
        val c = category ?: return null
        if (!canSave) return null
        return ChatReport(
            id = id,
            createdAtMillis = createdAtMillis,
            category = c,
            note = note.trim().ifEmpty { null },
            replyText = replyText,
            promptText = if (includePrompt) promptText?.ifBlank { null } else null,
            verdict = context.verdict,
            modelId = context.modelId,
            appVersion = appVersion,
        )
    }
}
