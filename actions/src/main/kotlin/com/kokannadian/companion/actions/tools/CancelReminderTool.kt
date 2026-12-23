package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optBooleanStrict
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.core.CompanionTool
import com.kokannadian.companion.core.ToolResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Two-step cancel: without `"confirmed": true` this only returns the confirmation prompt
 * (ok=false, data.error="confirmation_required") and changes nothing.
 */
class CancelReminderTool(
    private val engine: ReminderEngine,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = NAME
    override val description = "Cancel a scheduled reminder by id or by matching its text. Requires user confirmation."
    override val requiresConfirmation = true
    override val parametersJsonSchema = """
        {"type":"object","properties":{
          "id":{"type":"string","description":"Reminder id from list_reminders"},
          "match":{"type":"string","description":"Case-insensitive part of the reminder text; must match exactly one"},
          "confirmed":{"type":"boolean","default":false,"description":"true only after the user explicitly confirmed"}
        },"anyOf":[{"required":["id"]},{"required":["match"]}]}
    """.trimIndent()

    override suspend fun invoke(argsJson: String): ToolResult = withContext(io) {
        val o = try { parseArgs(argsJson) } catch (e: InvalidArgsException) { return@withContext Results.invalidArgs(e) }
        val id: String?
        val match: String?
        val confirmed: Boolean
        try {
            id = o.optStringStrict("id")?.trim()?.takeIf { it.isNotEmpty() }
            match = o.optStringStrict("match")?.trim()?.takeIf { it.isNotEmpty() }
            confirmed = o.optBooleanStrict("confirmed") ?: false
        } catch (e: InvalidArgsException) {
            return@withContext Results.invalidArgs(e)
        }
        val zone = engine.clock.zone
        val target: Reminder = when {
            id != null -> engine.store.get(id)
                ?: return@withContext Results.error("not_found", "I couldn't find that reminder.", "no reminder with id $id")
            match != null -> {
                val hits = engine.store.all().filter { it.message.contains(match, ignoreCase = true) }
                when (hits.size) {
                    0 -> return@withContext Results.error("not_found", "I couldn't find a reminder matching \"$match\".", "no match")
                    1 -> hits.single()
                    else -> return@withContext Results.error("invalid_args", "More than one reminder matches \"$match\". Which one did you mean?", "ambiguous match") {
                        put("candidates", JSONArray().also { a -> hits.forEach { a.put(it.toJson(zone)) } })
                    }
                }
            }
            else -> return@withContext Results.error("invalid_args", "Which reminder should I cancel?", "id or match is required")
        }
        val whenText = ReminderTime.describe(Instant.ofEpochMilli(target.triggerAtMillis), engine.clock.instant(), zone)
        if (!confirmed) {
            return@withContext ToolResult(
                ok = false,
                message = "Cancel your reminder \"${target.message}\" at $whenText?",
                data = JSONObject().put("error", "confirmation_required").put("reminder", target.toJson(zone)).toString(),
            )
        }
        engine.cancel(target.id)
        Results.success("Cancelled your reminder \"${target.message}\".", JSONObject().put("cancelled", target.toJson(zone)))
    }

    companion object { const val NAME = "cancel_reminder" }
}
