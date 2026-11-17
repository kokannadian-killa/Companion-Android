package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.notes.NoteStore
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.util.UUID

/** create_note: saves a note in app-private storage on the phone (no permission, nothing leaves the device). */
class CreateNoteTool(
    private val store: NoteStore,
    private val clock: Clock,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : CompanionTool {
    override val name = ToolNames.CREATE_NOTE
    override val description = "Save a short note for the user on the phone."
    override val allowsAutoApprove = true

    override fun approvalSummary(argsJson: String): String =
        summaryOr("save a note") {
            val o = parseArgs(argsJson)
            val title = o.optText(200, "title")
            val body = o.optText(5000, "body", "text")
            when {
                title != null -> "save a note ${quoteForCard(title)}"
                body != null -> "save a note: ${quoteForCard(body)}"
                else -> "save a note"
            }
        }

    override val parametersJsonSchema =
        """{"type":"object","properties":{"title":{"type":"string","maxLength":200},""" +
            """"body":{"type":"string","minLength":1,"maxLength":5000}},"required":["body"]}"""

    /** Writes user-visible text, so who asked matters: only [invoke] with a [CallOrigin] runs (ToolRegistry passes it). */
    override suspend fun invoke(argsJson: String): ToolResult =
        Results.error("internal", "Something went wrong. Please try again.", "call origin missing")

    override suspend fun invoke(
        argsJson: String,
        origin: CallOrigin,
    ): ToolResult {
        val note =
            try {
                val o = parseArgs(argsJson)
                val body = o.optText(5000, "body", "text") ?: throw InvalidArgsException("What should the note say?", "body is required")
                Note(newId(), o.optText(200, "title"), body, clock.millis(), aiWritten = origin == CallOrigin.MODEL)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        try {
            withContext(io) { store.add(note) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return Results.error("internal", "Something went wrong saving that note.", e.message, toolLine(Fixed.SAVE_NOTE_FAILED))
        }
        return Results.success("Saved your note" + (note.title?.let { " \"$it\"" } ?: "") + ".", note.toJson())
    }
}
