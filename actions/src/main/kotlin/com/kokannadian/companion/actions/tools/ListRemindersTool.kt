package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optIntStrict
import com.kokannadian.companion.actions.internal.parseArgs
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

class ListRemindersTool(
    private val engine: ReminderEngine,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = NAME
    override val description = "List the upcoming reminders the companion has set."
    override val requiresConfirmation = false
    override val parametersJsonSchema = """{"type":"object","properties":{"limit":{"type":"integer","minimum":1,"maximum":100,"default":20}}}"""

    override suspend fun invoke(argsJson: String): ToolResult {
        val limit = try {
            (parseArgs(argsJson).optIntStrict("limit") ?: DEFAULT_LIMIT).also {
                if (it !in 1..100) throw InvalidArgsException("I can list between 1 and 100 reminders.", "limit out of range: $it")
            }
        } catch (e: InvalidArgsException) {
            return Results.invalidArgs(e)
        }
        val clock = engine.clock
        val all = withContext(io) { engine.store.all() }
        val shown = all.take(limit)
        val arr = JSONArray().also { a -> shown.forEach { a.put(it.toJson(clock.zone)) } }
        val data = JSONObject().put("reminders", arr).put("count", all.size)
        if (all.isEmpty()) return Results.success("You don't have any reminders set.", data)
        val now = clock.instant()
        val lines = shown.joinToString("\n") {
            "- \"${it.message}\" at ${ReminderTime.describe(Instant.ofEpochMilli(it.triggerAtMillis), now, clock.zone)}${ReminderTime.describeRepeat(it.repeat)}"
        }
        val header = "You have ${all.size} upcoming reminder${if (all.size == 1) "" else "s"}" + (if (shown.size < all.size) " (showing ${shown.size})" else "") + ":"
        return Results.success("$header\n$lines", data)
    }

    companion object {
        const val NAME = "list_reminders"
        const val DEFAULT_LIMIT = 20
    }
}
