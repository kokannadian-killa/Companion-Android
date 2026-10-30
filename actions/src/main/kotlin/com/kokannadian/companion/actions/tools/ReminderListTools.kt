package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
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
import java.time.temporal.ChronoUnit

private fun ReminderEngine.describe(r: Reminder): String {
    val at = java.time.Instant.ofEpochMilli(r.triggerAtMillis)
    return "\"${r.text}\" at ${ReminderTime.describe(at, clock.instant(), clock.zone)}${ReminderTime.describeRepeat(r.repeat)}"
}

/** list_reminders: read-only list of the pending reminders, soonest first. No approval needed. */
class ListRemindersTool(
    private val engine: ReminderEngine,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.LIST_REMINDERS
    override val description = "List the user's upcoming reminders (soonest first), with their ids for cancel_reminder."
    override val requiresConfirmation = false
    override val parametersJsonSchema = """{"type":"object","properties":{},"required":[]}"""

    override suspend fun invoke(argsJson: String): ToolResult {
        try {
            parseArgs(argsJson)
        } catch (e: InvalidArgsException) {
            return Results.invalidArgs(e)
        }
        val all =
            try {
                withContext(io) { engine.store.all() }.sortedBy { it.triggerAtMillis }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "I couldn't read your reminders.", e.message)
            }
        val msg =
            if (all.isEmpty()) {
                "You don't have any reminders set."
            } else {
                "You have ${all.size} reminder" + (if (all.size == 1) "" else "s") + ": " + all.joinToString("; ") { engine.describe(it) } +
                    "."
            }
        return Results.success(msg, JSONObject().put("reminders", JSONArray(all.map { it.toJson(engine.clock.zone) })))
    }
}

/**
 * cancel_reminder: by `id` (from list_reminders / set_reminder data), or by matching `text` (case-insensitive
 * substring) and/or `at` (same minute). Needs Allow; the card names the reminder. Cancels the alarm and removes the
 * stored reminder. Zero or several matches change nothing and come back as not_found / ambiguous.
 *
 * The match is resolved *before* the approval card exists ([bindForApproval]): the request is bound to that one
 * reminder's `{"id":...}`, the card shows its text and time, and Allow cancels exactly that id. If it went off or was
 * removed in the meantime, the run fails cleanly with not_found. No match / several matches / bad args are answered
 * straight away, without a card.
 */
class CancelReminderTool(
    private val engine: ReminderEngine,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.CANCEL_REMINDER
    override val description =
        "Cancel one of the user's reminders, by `id` (preferred, from list_reminders) or by matching its `text` and/or time `at`."
    override val requiresConfirmation = true
    override val parametersJsonSchema =
        """{"type":"object","properties":{"id":{"type":"string"},""" +
            """"text":{"type":"string","maxLength":500,"description":"Words from the reminder, e.g. \"call mom\""},""" +
            """"at":{"type":"string","description":"ISO-8601 local date-time of the reminder"}},"required":[]}"""

    internal sealed interface Match {
        data class One(
            val reminder: Reminder,
        ) : Match

        data class Many(
            val candidates: List<Reminder>,
        ) : Match

        data object None : Match
    }

    /** @throws InvalidArgsException */
    internal fun resolve(argsJson: String): Match {
        val o = parseArgs(argsJson)
        val id = o.optStringStrict("id")?.trim()?.takeIf { it.isNotEmpty() }
        val text = o.optText(500, "text", "message")
        val atRaw = o.optStringStrict("at", "time")?.takeIf { it.isNotBlank() }
        if (id == null && text == null && atRaw == null) {
            throw InvalidArgsException("Which reminder should I cancel?", "id, text or at is required")
        }
        val at =
            atRaw?.let {
                ReminderTime.parseIso(it, engine.clock.zone)
                    ?: throw InvalidArgsException("I couldn't understand that time.", "at is not ISO-8601: $it")
            }
        if (id != null) return engine.store.get(id)?.let { Match.One(it) } ?: Match.None
        val atMinute = at?.truncatedTo(ChronoUnit.MINUTES)?.toEpochMilli()
        val hits =
            engine.store.all().sortedBy { it.triggerAtMillis }.filter { r ->
                (text == null || r.text.contains(text, ignoreCase = true)) &&
                    (atMinute == null || r.triggerAtMillis / 60_000 == atMinute / 60_000)
            }
        // Prefer an exact text match when a substring matched several ("call mom" vs "call mom's doctor").
        val exact = if (text != null && hits.size > 1) hits.filter { it.text.equals(text, ignoreCase = true) } else hits
        return when {
            exact.size == 1 -> Match.One(exact.single())
            hits.isEmpty() -> Match.None
            else -> Match.Many(hits)
        }
    }

    override fun bindForApproval(argsJson: String): ApprovalBinding =
        try {
            when (val m = resolve(argsJson)) {
                is Match.One -> ApprovalBinding.Bind(JSONObject().put("id", m.reminder.id).toString())
                else -> ApprovalBinding.Reject(noUniqueMatch(m))
            }
        } catch (e: InvalidArgsException) {
            ApprovalBinding.Reject(Results.invalidArgs(e))
        } catch (e: RuntimeException) {
            ApprovalBinding.Bind(argsJson) // store trouble: let the approved run report it
        }

    private fun noUniqueMatch(m: Match): ToolResult =
        when (m) {
            is Match.Many ->
                Results.error(
                    "ambiguous",
                    "A few reminders match: ${m.candidates.joinToString("; ") { engine.describe(it) }}. Which one?",
                ) { put("candidates", JSONArray(m.candidates.map { it.toJson(engine.clock.zone) })) }
            else -> Results.error("not_found", "I couldn't find that reminder. It may have already gone off.")
        }

    override fun approvalSummary(argsJson: String): String =
        summaryOr("cancel a reminder") {
            when (val m = resolve(argsJson)) {
                is Match.One -> "cancel your reminder ${engine.describe(m.reminder)}"
                else -> {
                    val text = parseArgs(argsJson).optText(500, "text", "message")
                    if (text != null) "cancel your reminder ${quoteForCard(text)}" else "cancel a reminder"
                }
            }
        }

    override suspend fun invoke(argsJson: String): ToolResult {
        val match =
            try {
                withContext(io) { resolve(argsJson) }
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "I couldn't read your reminders.", e.message)
            }
        return when (match) {
            Match.None, is Match.Many -> noUniqueMatch(match)
            is Match.One -> {
                val r = match.reminder
                val described = engine.describe(r)
                try {
                    withContext(io) { engine.cancel(r.id) }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    return Results.error("internal", "Something went wrong cancelling that reminder.", e.message)
                }
                Results.success("Cancelled your reminder $described.", r.toJson(engine.clock.zone).put("cancelled", true))
            }
        }
    }
}
