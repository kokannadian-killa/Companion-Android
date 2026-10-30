package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.notes.NoteStore
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * delete_note: deletes one saved note by `id` (from list_notes / create_note data). Always needs Allow, and "don't ask
 * again" is never offered (allowsAutoApprove = false): a delete can't be undone.
 *
 * The note is looked up *before* the card exists ([bindForApproval]): the request is bound to that note's `{"id":...}`
 * and the card names it (`delete your note "groceries"`). An unknown id is answered straight away, without a card. If
 * the note is gone by the time Allow is tapped, the run fails cleanly with not_found and nothing else is touched.
 */
class DeleteNoteTool(
    private val store: NoteStore,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.DELETE_NOTE
    override val description = "Delete one of the user's saved notes by its `id` (from list_notes). Asks the user first."
    override val requiresConfirmation = true
    override val allowsAutoApprove = false
    override val parametersJsonSchema =
        """{"type":"object","properties":{"id":{"type":"string","minLength":1,"description":"The note's id from list_notes"}},""" +
            """"required":["id"]}"""

    /** @throws InvalidArgsException */
    private fun idOf(argsJson: String): String =
        parseArgs(argsJson).optStringStrict("id")?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw InvalidArgsException("Which note should I delete?", "id is required")

    override fun bindForApproval(argsJson: String): ApprovalBinding =
        try {
            val id = idOf(argsJson)
            if (store.get(id) == null) {
                ApprovalBinding.Reject(notFound())
            } else {
                ApprovalBinding.Bind(JSONObject().put("id", id).toString())
            }
        } catch (e: InvalidArgsException) {
            ApprovalBinding.Reject(Results.invalidArgs(e))
        } catch (e: RuntimeException) {
            ApprovalBinding.Bind(argsJson) // store trouble: the approved run reports it
        }

    override fun approvalSummary(argsJson: String): String =
        summaryOr("delete a note") {
            store.get(idOf(argsJson))?.let { "delete your note ${quoteForCard(label(it))}" } ?: "delete a note"
        }

    override suspend fun invoke(argsJson: String): ToolResult {
        val id =
            try {
                idOf(argsJson)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        val removed =
            try {
                withContext(io) { store.remove(id) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "Something went wrong deleting that note.", e.message)
            } ?: return notFound()
        return Results.success("Deleted your note ${quoteForCard(label(removed))}.", removed.toJson().put("deleted", true))
    }

    private fun notFound() = Results.error("not_found", "I couldn't find that note. It may already be deleted.")

    internal companion object {
        /** Title, else the body's first line: what the card and the list call the note. */
        fun label(n: Note): String = n.title?.takeIf { it.isNotBlank() } ?: n.body.lineSequence().first()
    }
}
