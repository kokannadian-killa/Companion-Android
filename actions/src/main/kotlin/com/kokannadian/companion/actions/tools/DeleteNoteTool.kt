package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.cardText
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.notes.NoteStore
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * delete_note: deletes one saved note by `id` (from list_notes / create_note data), or by `text`, words from its title
 * or body (K6: "delete my note about groceries" typed in the chat). Always needs Allow, and "don't ask again" is never
 * offered (allowsAutoApprove = false): a delete can't be undone.
 *
 * The note is looked up *before* the card exists ([bindForApproval]): the request is bound to that one note's
 * `{"id":...}` and the card names it (`delete your note "groceries"`). An unknown id or text is answered straight away,
 * without a card, and so is text that matches several notes (they are listed; nothing is guessed). If the note is
 * gone by the time Allow is tapped, the run fails cleanly with not_found and nothing else is touched.
 */
class DeleteNoteTool(
    private val store: NoteStore,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.DELETE_NOTE
    override val description =
        "Delete one of the user's saved notes by its `id` (preferred, from list_notes) or by `text` from its title or body. " +
            "Asks the user first."
    override val requiresConfirmation = true
    override val allowsAutoApprove = false
    override val parametersJsonSchema =
        """{"type":"object","properties":{"id":{"type":"string","minLength":1,"description":"The note's id from list_notes"},""" +
            """"text":{"type":"string","maxLength":200,"description":"Words from the note's title or body, e.g. \"groceries\""}},""" +
            """"required":[]}"""

    internal sealed interface Match {
        data class One(
            val note: Note,
        ) : Match

        data class Many(
            val candidates: List<Note>,
        ) : Match

        data object None : Match
    }

    /**
     * The one note [argsJson] means: by `id` if given, else every note whose title or body contains `text` (any case).
     * Several hits narrow to an exact title / first-line match ("groceries" vs "groceries for the party").
     * @throws InvalidArgsException
     */
    internal fun resolve(argsJson: String): Match {
        val o = parseArgs(argsJson)
        val id = o.optStringStrict("id")?.trim()?.takeIf { it.isNotEmpty() }
        if (id != null) return store.get(id)?.let { Match.One(it) } ?: Match.None
        val text =
            o.optText(MAX_TEXT, "text")?.trim('"', '\'', ' ')?.takeIf { it.isNotEmpty() }
                ?: throw InvalidArgsException("Which note should I delete?", "id or text is required", toolLine(Fixed.WHICH_NOTE))
        val hits =
            store.all().filter { n ->
                n.title?.contains(text, ignoreCase = true) == true || n.body.contains(text, ignoreCase = true)
            }
        val exact = if (hits.size > 1) hits.filter { label(it).equals(text, ignoreCase = true) } else hits
        return when {
            exact.size == 1 -> Match.One(exact.single())
            hits.isEmpty() -> Match.None
            else -> Match.Many(hits)
        }
    }

    override fun bindForApproval(argsJson: String): ApprovalBinding =
        try {
            when (val m = resolve(argsJson)) {
                is Match.One -> ApprovalBinding.Bind(JSONObject().put("id", m.note.id).toString())
                else -> ApprovalBinding.Reject(noUniqueMatch(m))
            }
        } catch (e: InvalidArgsException) {
            ApprovalBinding.Reject(Results.invalidArgs(e))
        } catch (e: RuntimeException) {
            ApprovalBinding.Bind(argsJson) // store trouble: the approved run reports it
        }

    override fun approvalSummary(argsJson: String): String =
        summaryOr("delete a note") {
            (resolve(argsJson) as? Match.One)?.let { "delete your note ${quoteForCard(label(it.note))}" } ?: "delete a note"
        }

    /** [approvalSummary]'s screen form, built from the same match. */
    override fun approvalDisplay(argsJson: String): ToolText =
        try {
            (resolve(argsJson) as? Match.One)?.let { ToolText.DeleteNoteSummary(cardText(label(it.note))) }
                ?: toolLine(Fixed.DELETE_NOTE_GENERIC_SUMMARY)
        } catch (e: InvalidArgsException) {
            toolLine(Fixed.DELETE_NOTE_GENERIC_SUMMARY)
        } catch (e: RuntimeException) {
            toolLine(Fixed.DELETE_NOTE_GENERIC_SUMMARY)
        }

    override suspend fun invoke(argsJson: String): ToolResult {
        val match =
            try {
                withContext(io) { resolve(argsJson) }
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "Something went wrong deleting that note.", e.message, toolLine(Fixed.DELETE_NOTE_FAILED))
            }
        val id = (match as? Match.One)?.note?.id ?: return noUniqueMatch(match)
        val removed =
            try {
                withContext(io) { store.remove(id) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "Something went wrong deleting that note.", e.message, toolLine(Fixed.DELETE_NOTE_FAILED))
            } ?: return notFound()
        return Results.success(
            "Deleted your note ${quoteForCard(label(removed))}.",
            removed.toJson().put("deleted", true),
            ToolText.NoteDeleted(cardText(label(removed))),
        )
    }

    /**
     * Several notes match, or none does (K6 follow-up): a plain answer, not a failure. It is ok=true with `"answered": true`
     * and `"deleted": false`, so the chat reads the message back as-is with no "couldn't do that" wrapper. Nothing was
     * deleted and no card is shown. On the typed path the registry's [ApprovalBinding.Reject] still reports ok=false
     * (a rejected binding never counts as done), and the `answered` flag is what the chat goes by.
     */
    private fun noUniqueMatch(m: Match): ToolResult =
        when (m) {
            is Match.Many ->
                answer(
                    "several",
                    "A few notes match: ${m.candidates.joinToString("; ") { quoteForCard(label(it)) }}. Which one?",
                    ToolText.NotesMatch(m.candidates.map { cardText(label(it)) }),
                ) {
                    put("candidates", JSONArray(m.candidates.map { it.toJson() }))
                }
            else -> notFound()
        }

    private fun notFound() = answer("none", "I couldn't find that note. It may already be deleted.", toolLine(Fixed.NOTE_NOT_FOUND))

    private fun answer(
        match: String,
        message: String,
        display: ToolText,
        extra: JSONObject.() -> Unit = {},
    ): ToolResult =
        Results.success(
            message,
            JSONObject()
                .put("answered", true)
                .put("deleted", false)
                .put("match", match)
                .apply(extra),
            display,
        )

    internal companion object {
        const val MAX_TEXT = 200

        /** Title, else the body's first line: what the card and the list call the note. */
        fun label(n: Note): String = n.title?.takeIf { it.isNotBlank() } ?: n.body.lineSequence().first()
    }
}
