package com.kokannadian.companion.actions.tools

import android.Manifest
import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optIntStrict
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.reminders.NotificationAccess
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.core.CompanionTool
import com.kokannadian.companion.core.ToolResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** Parsed, validated set_reminder args. */
data class SetReminderArgs(val message: String, val triggerAt: Instant, val repeat: Repeat) {
    companion object {
        const val MAX_MESSAGE = 500

        /** @throws InvalidArgsException */
        internal fun parse(argsJson: String, now: Instant, zone: ZoneId): SetReminderArgs {
            val o = parseArgs(argsJson)
            val message = o.optStringStrict("message")?.trim().orEmpty()
            if (message.isEmpty()) throw InvalidArgsException("What should I remind you about?", "message is required")
            if (message.length > MAX_MESSAGE) throw InvalidArgsException("That reminder is too long (max $MAX_MESSAGE characters).", "message too long")

            val time = o.optStringStrict("time")?.takeIf { it.isNotBlank() }
            val inMinutes = o.optIntStrict("in_minutes")
            if (time != null && inMinutes != null) throw InvalidArgsException("Give me either a time or a number of minutes, not both.", "time and in_minutes are mutually exclusive")
            val at = when {
                inMinutes != null -> {
                    if (inMinutes < 1 || inMinutes > ReminderTime.MAX_IN_MINUTES) throw InvalidArgsException("I can set reminders from 1 minute to 1 year ahead.", "in_minutes out of range: $inMinutes")
                    ReminderTime.inMinutes(now, inMinutes)
                }
                time != null -> {
                    val t = ReminderTime.parseIso(time, zone) ?: throw InvalidArgsException("I couldn't understand that time.", "time is not ISO-8601: $time")
                    if (!t.isAfter(now)) throw InvalidArgsException("That time has already passed.", "time is in the past: $time")
                    if (t.isAfter(ReminderTime.inMinutes(now, ReminderTime.MAX_IN_MINUTES))) throw InvalidArgsException("I can set reminders up to 1 year ahead.", "time too far ahead")
                    t
                }
                else -> throw InvalidArgsException("When should I remind you?", "time or in_minutes is required")
            }
            val repeatRaw = o.optStringStrict("repeat")
            val repeat = Repeat.fromWire(repeatRaw) ?: throw InvalidArgsException("I can repeat reminders daily or weekly.", "repeat must be none|daily|weekly, got $repeatRaw")
            return SetReminderArgs(message, at, repeat)
        }
    }
}

class SetReminderTool(
    private val engine: ReminderEngine,
    private val notificationAccess: NotificationAccess,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : CompanionTool {
    override val name = NAME
    override val description = "Set a reminder that shows a notification at a time (ISO-8601) or in N minutes, optionally repeating daily or weekly."
    override val requiresConfirmation = false
    override val parametersJsonSchema = """
        {"type":"object","properties":{
          "message":{"type":"string","minLength":1,"maxLength":500,"description":"What to remind the user about"},
          "time":{"type":"string","format":"date-time","description":"ISO-8601 absolute time; device-local if no offset"},
          "in_minutes":{"type":"integer","minimum":1,"maximum":525600,"description":"Minutes from now"},
          "repeat":{"type":"string","enum":["none","daily","weekly"],"default":"none"}
        },"required":["message"],"oneOf":[{"required":["time"]},{"required":["in_minutes"]}]}
    """.trimIndent()

    override suspend fun invoke(argsJson: String): ToolResult {
        val clock = engine.clock
        val now = clock.instant()
        val args = try {
            SetReminderArgs.parse(argsJson, now, clock.zone)
        } catch (e: InvalidArgsException) {
            return Results.invalidArgs(e)
        }
        when (notificationAccess.status()) {
            NotificationAccess.Status.NEEDS_RUNTIME_PERMISSION -> return Results.needsPermission(
                Manifest.permission.POST_NOTIFICATIONS,
                "I need permission to show notifications so your reminder can pop up.",
            )
            NotificationAccess.Status.DISABLED_BY_USER -> return Results.error(
                "notifications_disabled",
                "Notifications are turned off for this app, so I can't show reminders. You can turn them on in Settings.",
            )
            NotificationAccess.Status.GRANTED -> Unit
        }
        val reminder = Reminder(newId(), args.message, args.triggerAt.toEpochMilli(), args.repeat, now.toEpochMilli())
        val exact = withContext(io) { engine.add(reminder) }
        val whenText = ReminderTime.describe(args.triggerAt, now, clock.zone)
        val msg = buildString {
            append("Okay, I'll remind you to \"").append(args.message).append("\" at ").append(whenText)
            append(ReminderTime.describeRepeat(args.repeat)).append('.')
            if (!exact) append(" It might be a few minutes late because exact alarms are off for this app.")
        }
        return Results.success(msg, reminder.toJson(clock.zone).put("exact", exact))
    }

    companion object { const val NAME = "set_reminder" }
}
