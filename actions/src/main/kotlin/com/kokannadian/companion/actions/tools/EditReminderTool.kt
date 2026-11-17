package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optLongStrict
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant

/**
 * edit_reminder: change one reminder's `text`, time (`at` or `in_minutes`) and/or `repeat`, by `id` (from
 * list_reminders / set_reminder). Fields left out stay as they are; `"repeat": null` (or "none") stops it repeating.
 *
 * Needs Allow (never auto-approved); the card shows old → new. The change is resolved *before* the card exists
 * ([bindForApproval]): `in_minutes` becomes an absolute `at`, so Allow applies exactly what the card showed. It is
 * applied atomically ([ReminderEngine.replace]): the new reminder is saved and armed, or, if that fails, the old one is
 * saved and armed again; never a half-edited reminder or a reminder without its alarm.
 *
 * Changing the time or the rule starts the series afresh from the new first occurrence (a `count` counts from there);
 * changing only the text keeps the series where it is. Any pending snooze is dropped when the time or rule changes.
 */
class EditReminderTool(
    private val engine: ReminderEngine,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.EDIT_REMINDER
    override val description =
        "Change one of the user's reminders by `id` (from list_reminders): its `text`, its time (`at` ISO-8601 local, or " +
            "`in_minutes`) and/or `repeat`. Leave out what stays the same; `repeat: null` stops it repeating."
    override val requiresConfirmation = true

    override val parametersJsonSchema =
        """{"type":"object","properties":{""" +
            """"id":{"type":"string","description":"The reminder's id from list_reminders"},""" +
            """"text":{"type":"string","minLength":1,"maxLength":500,"description":"New text; omit to keep it"},""" +
            """"at":{"type":"string","description":"New ISO-8601 local date-time, e.g. 2026-10-31T09:00; omit to keep the time"},""" +
            """"in_minutes":{"type":"integer","minimum":1,"maximum":525600,""" +
            """"description":"New time as minutes from now; use instead of at"},""" +
            """"repeat":{"anyOf":[${RepeatArg.SCHEMA},{"type":"null"}],""" +
            """"description":"New repeat rule; null stops repeating; omit to keep it"}""" +
            """},"required":["id"],"additionalProperties":false}"""

    internal sealed interface Plan {
        data class Change(
            val old: Reminder,
            val new: Reminder,
            /** The resolved args the approval is bound to (absolute time, only the fields being changed). */
            val bound: JSONObject,
        ) : Plan

        data object NotFound : Plan
    }

    /** @throws InvalidArgsException */
    internal fun resolve(argsJson: String): Plan {
        val o = parseArgs(argsJson)
        val id =
            o.optStringStrict("id")?.trim()?.takeIf { it.isNotEmpty() }
                ?: throw InvalidArgsException(
                    "Which reminder should I change? I need its id from your reminder list.",
                    "id is required",
                    toolLine(Fixed.WHICH_REMINDER_CHANGE),
                )
        val text = o.optText(SetReminderArgs.MAX_TEXT, "text", "message")
        val atRaw = o.optStringStrict("at", "time")?.takeIf { it.isNotBlank() }
        val inMinutes = o.optLongStrict("in_minutes")
        val repeatGiven = o.has("repeat")
        if (text == null && atRaw == null && inMinutes == null && !repeatGiven) {
            throw InvalidArgsException(
                "What should I change: the text, the time or how it repeats?",
                "nothing to change",
                toolLine(Fixed.WHAT_TO_CHANGE),
            )
        }
        if (atRaw != null && inMinutes != null) {
            throw InvalidArgsException(
                "Give me either a time or a number of minutes, not both.",
                "at and in_minutes are mutually exclusive",
                toolLine(Fixed.TIME_OR_MINUTES),
            )
        }
        val clock = engine.clock
        val now = clock.instant()
        val zone = clock.zone
        val newTime: Instant? =
            when {
                inMinutes != null -> {
                    if (inMinutes < 1 || inMinutes > ReminderTime.MAX_IN_MINUTES) {
                        throw InvalidArgsException(
                            "I can set reminders from 1 minute to 1 year ahead.",
                            "in_minutes out of range: $inMinutes",
                            toolLine(Fixed.MINUTES_RANGE),
                        )
                    }
                    ReminderTime.inMinutes(now, inMinutes)
                }
                atRaw != null -> {
                    val t =
                        ReminderTime.parseIso(atRaw, zone)
                            ?: throw InvalidArgsException(
                                "I couldn't understand that time.",
                                "at is not ISO-8601: $atRaw",
                                toolLine(Fixed.BAD_TIME),
                            )
                    when {
                        t.isAfter(ReminderTime.inMinutes(now, ReminderTime.MAX_IN_MINUTES.toLong())) ->
                            throw InvalidArgsException(
                                "I can set reminders up to 1 year ahead.",
                                "at more than a year ahead: $atRaw",
                                toolLine(Fixed.MAX_YEAR),
                            )
                        t.isAfter(now) -> t
                        now.toEpochMilli() - t.toEpochMilli() <= SetReminderArgs.PAST_GRACE_MS -> now.plusMillis(SetReminderArgs.SOON_MS)
                        else -> throw InvalidArgsException(
                            "That time has already passed.",
                            "at is in the past: $atRaw",
                            toolLine(Fixed.TIME_PASSED),
                        )
                    }
                }
                else -> null
            }
        val rule = if (repeatGiven) RepeatArg.parse(o.opt("repeat")) else null
        val old = engine.store.get(id) ?: return Plan.NotFound

        val newRule = rule ?: old.repeat
        val new =
            if (newTime != null || rule != null) {
                val plan = RepeatArg.plan(newTime ?: Instant.ofEpochMilli(old.triggerAtMillis), newRule, zone)
                old.copy(
                    text = text ?: old.text,
                    triggerAtMillis = plan.triggerAt.toEpochMilli(),
                    repeat = newRule,
                    anchor = plan.anchor,
                    occurrence = 1,
                    snoozeAtMillis = null,
                    missed = false,
                    zoneId = if (newRule.isRepeating) zone.id else null,
                )
            } else {
                old.copy(text = text ?: old.text)
            }
        val bound = JSONObject().put("id", id)
        if (text != null) bound.put("text", text)
        if (newTime != null) {
            bound.put(
                "at",
                Instant
                    .ofEpochMilli(new.triggerAtMillis)
                    .atZone(zone)
                    .toOffsetDateTime()
                    .toString(),
            )
        }
        if (rule != null) bound.put("repeat", rule.toJsonOrNull() ?: JSONObject.NULL)
        return Plan.Change(old, new, bound)
    }

    private fun unchanged(p: Plan.Change) = p.old == p.new

    override fun bindForApproval(argsJson: String): ApprovalBinding =
        try {
            when (val p = resolve(argsJson)) {
                Plan.NotFound -> ApprovalBinding.Reject(notFound())
                is Plan.Change ->
                    if (unchanged(p)) ApprovalBinding.Reject(noChange(p.old)) else ApprovalBinding.Bind(p.bound.toString())
            }
        } catch (e: InvalidArgsException) {
            ApprovalBinding.Reject(Results.invalidArgs(e))
        } catch (e: RuntimeException) {
            ApprovalBinding.Bind(argsJson) // store trouble: let the approved run report it
        }

    override fun approvalSummary(argsJson: String): String =
        summaryOr("change a reminder") {
            when (val p = resolve(argsJson)) {
                Plan.NotFound -> "change a reminder"
                is Plan.Change -> "change your reminder ${engine.describe(p.old)} → ${engine.describe(p.new)}"
            }
        }

    /** [approvalSummary]'s screen form, built from the same plan. */
    override fun approvalDisplay(argsJson: String): ToolText =
        try {
            when (val p = resolve(argsJson)) {
                Plan.NotFound -> toolLine(Fixed.CHANGE_GENERIC_SUMMARY)
                is Plan.Change -> ToolText.ChangeSummary(engine.displayOf(p.old), engine.displayOf(p.new))
            }
        } catch (e: InvalidArgsException) {
            toolLine(Fixed.CHANGE_GENERIC_SUMMARY)
        } catch (e: RuntimeException) {
            toolLine(Fixed.CHANGE_GENERIC_SUMMARY)
        }

    private fun notFound() =
        Results.error(
            "not_found",
            "I couldn't find that reminder. It may have already gone off or been cancelled.",
            display = toolLine(Fixed.REMINDER_NOT_FOUND_EDIT),
        )

    private fun noChange(r: Reminder) =
        Results.error(
            "no_change",
            "Your reminder is already ${engine.describe(r)}, so nothing changed.",
            display = ToolText.AlreadyIs(engine.displayOf(r)),
        ) {
            put("reminder", r.toJson(engine.clock.zone))
        }

    /** Writes user-visible text, so who asked matters: only [invoke] with a [CallOrigin] runs (ToolRegistry passes it). */
    override suspend fun invoke(argsJson: String): ToolResult =
        Results.error("internal", "Something went wrong. Please try again.", "call origin missing", toolLine(Fixed.GENERIC_FAILED))

    /** A user edit in the app ([CallOrigin.USER]) clears [Reminder.aiWritten]; the model's edit sets it. */
    override suspend fun invoke(
        argsJson: String,
        origin: CallOrigin,
    ): ToolResult {
        val planned =
            try {
                withContext(io) { resolve(argsJson) }
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "I couldn't read your reminders.", e.message, toolLine(Fixed.READ_REMINDERS_FAILED))
            }
        if (planned !is Plan.Change) return notFound()
        if (unchanged(planned)) return noChange(planned.old)
        val plan = planned.copy(new = planned.new.copy(aiWritten = origin == CallOrigin.MODEL))
        val exact =
            try {
                withContext(io) { engine.replace(plan.old, plan.new) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // replace() restored the old reminder and its alarm.
                return Results.error(
                    "internal",
                    "I couldn't change that reminder, so it's unchanged. Please try again.",
                    e.message,
                    toolLine(Fixed.CHANGE_FAILED),
                )
            }
        val zone = engine.clock.zone
        return Results.success(
            "Changed your reminder to ${engine.describe(plan.new)}.",
            plan.new
                .toJson(zone)
                .put("exact", exact)
                .put("previous", plan.old.toJson(zone)),
            ToolText.Changed(engine.displayOf(plan.new)),
        )
    }
}
