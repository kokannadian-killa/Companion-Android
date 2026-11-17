package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optIntStrict
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.notes.NoteStore
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** list_notes: read-only, newest first, optional case-insensitive `query` filter. No approval needed. */
class ListNotesTool(
    private val store: NoteStore,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.LIST_NOTES
    override val description = "List the notes the user saved on the phone (newest first), optionally only ones containing `query`."
    override val requiresConfirmation = false
    override val parametersJsonSchema =
        """{"type":"object","properties":{"query":{"type":"string","maxLength":100},""" +
            """"limit":{"type":"integer","minimum":1,"maximum":$MAX_LIMIT,"default":$DEFAULT_LIMIT},""" +
            """"offset":{"type":"integer","minimum":0,"default":0}},"required":[]}"""

    override suspend fun invoke(argsJson: String): ToolResult {
        val (query, limit, offset) =
            try {
                val o = parseArgs(argsJson)
                val limit = o.optIntStrict("limit") ?: DEFAULT_LIMIT
                if (limit !in 1..MAX_LIMIT) throw InvalidArgsException("I can list 1 to $MAX_LIMIT notes.", "limit out of range: $limit")
                // offset: skip this many of the newest-first matches (the Reminders & Notes screen pages through them).
                val offset = o.optIntStrict("offset") ?: 0
                if (offset < 0) throw InvalidArgsException("I can't start the list there.", "offset out of range: $offset")
                Triple(o.optText(100, "query"), limit, offset)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        val all =
            try {
                withContext(io) { store.all() }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "I couldn't read your notes.", e.message, toolLine(Fixed.READ_NOTES_FAILED))
            }
        val matching =
            all
                .filter { n -> query == null || (n.title.orEmpty() + "\n" + n.body).contains(query, ignoreCase = true) }
                .sortedByDescending { it.createdAtMillis }
        val shown = matching.drop(offset).take(limit)
        val msg =
            when {
                shown.isEmpty() && offset > 0 && matching.isNotEmpty() ->
                    "You have ${matching.size} note" + (if (matching.size == 1) "" else "s") +
                        (if (query != null) " about \"$query\"" else "") + "; there are none past the first $offset."
                shown.isEmpty() && query != null -> "I couldn't find any notes about \"$query\"."
                shown.isEmpty() -> "You don't have any notes yet."
                else ->
                    "You have ${matching.size} note" + (if (matching.size == 1) "" else "s") +
                        (if (query != null) " about \"$query\"" else "") + ": " +
                        shown.joinToString("; ") {
                            it.title ?: it.body
                                .lineSequence()
                                .first()
                                .take(60)
                        } +
                        (if (matching.size > offset + shown.size) "; and ${matching.size - offset - shown.size} more." else ".")
            }
        return Results.success(
            msg,
            JSONObject().put("notes", JSONArray(shown.map { it.toJson() })).put("total", matching.size).put("offset", offset),
        )
    }

    internal companion object {
        const val DEFAULT_LIMIT = 10
        const val MAX_LIMIT = 50
    }
}
