package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.cardText
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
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
import java.time.temporal.ChronoUnit

/**
 * `"call mom" at 6:00 PM today` for a one-time reminder; `"pills" every day, next at 8:00 AM tomorrow` for a repeating
 * one (rule first, then the next time), plus `, snoozed until 3:10 PM today` when a snooze is pending.
 */
internal fun ReminderEngine.describe(r: Reminder): String {
    val now = clock.instant()
    val at = ReminderTime.describe(java.time.Instant.ofEpochMilli(r.triggerAtMillis), now, clock.zone)
    val snooze =
        r.snoozeAtMillis?.let { ", snoozed until " + ReminderTime.describe(java.time.Instant.ofEpochMilli(it), now, clock.zone) } ?: ""
    if (!r.repeat.isRepeating) return "\"${r.text}\" at $at$snooze"
    return "\"${r.text}\" ${ReminderTime.repeatLabel(r.repeat, r.anchorIn(r.zone(clock.zone)))}, next at $at$snooze"
}

/** [describe]'s typed screen form ([ToolText.Reminder]): same reminder, same moment, written by ToolCopy. */
internal fun ReminderEngine.displayOf(r: Reminder): ToolText.Reminder =
    ToolText.Reminder(
        text = r.text,
        atMillis = r.triggerAtMillis,
        rule = if (r.repeat.isRepeating) ToolText.Rule(r.repeat, r.anchorIn(r.zone(clock.zone))) else null,
        snoozeAtMillis = r.snoozeAtMillis,
        nowMillis = clock.instant().toEpochMilli(),
        zoneId = clock.zone.id,
    )

internal fun toolLine(f: Fixed) = ToolText.Line(f)

/** list_reminders: read-only list of the pending reminders, soonest first. No approval needed. */
class ListRemindersTool(
    private val engine: ReminderEngine,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.LIST_REMINDERS
    override val description =
        "List the user's upcoming reminders (soonest first): text, next time, repeat rule, and ids for edit_reminder / cancel_reminder."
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
                return Results.error("internal", "I couldn't read your reminders.", e.message, toolLine(Fixed.READ_REMINDERS_FAILED))
            }
        val msg =
            if (all.isEmpty()) {
                "You don't have any reminders set."
            } else {
                "You have ${all.size} reminder" + (if (all.size == 1) "" else "s") + ": " + all.joinToString("; ") { engine.describe(it) } +
                    "."
            }
        // The screen's repeat rule per reminder id, in the device language (the model reads repeat_label in data).
        val rules =
            all
                .filter { it.repeat.isRepeating }
                .associate { it.id to ToolText.Rule(it.repeat, it.anchorIn(it.zone(engine.clock.zone))) }
        return Results
            .success(msg, JSONObject().put("reminders", JSONArray(all.map { it.toJson(engine.clock.zone) })))
            .copy(itemDisplay = rules)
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
        "Cancel one of the user's reminders, by `id` (preferred, from list_reminders) or by matching its `text` and/or time `at`. " +
            "For a repeating reminder, `scope` \"next\" skips only the next one; \"all\" (default) stops it for good."
    override val requiresConfirmation = true
    override val parametersJsonSchema =
        """{"type":"object","properties":{"id":{"type":"string"},""" +
            """"text":{"type":"string","maxLength":500,"description":"Words from the reminder, e.g. \"call mom\""},""" +
            """"at":{"type":"string","description":"ISO-8601 local date-time of the reminder"},""" +
            """"scope":{"type":"string","enum":["next","all"],"default":"all",""" +
            """"description":"Repeating reminders: next = skip just the next one, all = cancel every future one"}},"required":[]}"""

    enum class Scope(
        val wire: String,
    ) {
        NEXT("next"),
        ALL("all"),
    }

    /** @throws InvalidArgsException */
    internal fun scopeOf(argsJson: String): Scope {
        val raw = parseArgs(argsJson).optStringStrict("scope")?.trim()?.takeIf { it.isNotEmpty() } ?: return Scope.ALL
        return Scope.entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) }
            ?: throw InvalidArgsException(
                "Should I skip just the next one or cancel them all?",
                "scope must be next|all, got $raw",
                toolLine(Fixed.SKIP_OR_ALL),
            )
    }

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
            throw InvalidArgsException(
                "Which reminder should I cancel?",
                "id, text or at is required",
                toolLine(Fixed.WHICH_REMINDER_CANCEL),
            )
        }
        val at =
            atRaw?.let {
                ReminderTime.parseIso(it, engine.clock.zone)
                    ?: throw InvalidArgsException("I couldn't understand that time.", "at is not ISO-8601: $it", toolLine(Fixed.BAD_TIME))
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
                is Match.One -> {
                    val scope = scopeOf(argsJson)
                    ApprovalBinding.Bind(JSONObject().put("id", m.reminder.id).put("scope", scope.wire).toString())
                }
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
                    display = ToolText.RemindersMatch(m.candidates.map { engine.displayOf(it) }),
                ) { put("candidates", JSONArray(m.candidates.map { it.toJson(engine.clock.zone) })) }
            else ->
                Results.error(
                    "not_found",
                    "I couldn't find that reminder. It may have already gone off.",
                    display = toolLine(Fixed.REMINDER_NOT_FOUND),
                )
        }

    override fun approvalSummary(argsJson: String): String =
        summaryOr("cancel a reminder") {
            when (val m = resolve(argsJson)) {
                is Match.One ->
                    if (scopeOf(argsJson) == Scope.NEXT && m.reminder.repeat.isRepeating) {
                        "skip the next one of your reminder ${engine.describe(m.reminder)} (it keeps repeating)"
                    } else if (m.reminder.repeat.isRepeating) {
                        "cancel your repeating reminder ${engine.describe(m.reminder)}, all future ones"
                    } else {
                        "cancel your reminder ${engine.describe(m.reminder)}"
                    }
                else -> {
                    val text = parseArgs(argsJson).optText(500, "text", "message")
                    if (text != null) "cancel your reminder ${quoteForCard(text)}" else "cancel a reminder"
                }
            }
        }

    /** [approvalSummary]'s screen form, built from the same match. */
    override fun approvalDisplay(argsJson: String): ToolText =
        try {
            when (val m = resolve(argsJson)) {
                is Match.One ->
                    if (scopeOf(argsJson) == Scope.NEXT && m.reminder.repeat.isRepeating) {
                        ToolText.SkipNextSummary(engine.displayOf(m.reminder))
                    } else if (m.reminder.repeat.isRepeating) {
                        ToolText.CancelRepeatingSummary(engine.displayOf(m.reminder))
                    } else {
                        ToolText.CancelSummary(engine.displayOf(m.reminder))
                    }
                else -> {
                    val text = parseArgs(argsJson).optText(500, "text", "message")
                    if (text != null) ToolText.CancelTextSummary(cardText(text)) else toolLine(Fixed.CANCEL_GENERIC_SUMMARY)
                }
            }
        } catch (e: InvalidArgsException) {
            toolLine(Fixed.CANCEL_GENERIC_SUMMARY)
        } catch (e: RuntimeException) {
            toolLine(Fixed.CANCEL_GENERIC_SUMMARY)
        }

    override suspend fun invoke(argsJson: String): ToolResult {
        val scope =
            try {
                scopeOf(argsJson)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        val match =
            try {
                withContext(io) { resolve(argsJson) }
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return Results.error("internal", "I couldn't read your reminders.", e.message, toolLine(Fixed.READ_REMINDERS_FAILED))
            }
        return when (match) {
            Match.None, is Match.Many -> noUniqueMatch(match)
            is Match.One -> {
                val r = match.reminder
                val described = engine.describe(r)
                if (scope == Scope.NEXT && r.repeat.isRepeating) return skipNext(r, described)
                try {
                    withContext(io) { engine.cancel(r.id) }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    return Results.error(
                        "internal",
                        "Something went wrong cancelling that reminder.",
                        e.message,
                        toolLine(Fixed.CANCEL_FAILED),
                    )
                }
                Results.success(
                    "Cancelled your reminder $described.",
                    r.toJson(engine.clock.zone).put("cancelled", true).put("scope", Scope.ALL.wire),
                    ToolText.Cancelled(engine.displayOf(r)),
                )
            }
        }
    }

    private suspend fun skipNext(
        r: Reminder,
        described: String,
    ): ToolResult {
        val zone = engine.clock.zone
        val res =
            try {
                withContext(io) { engine.skipNext(r.id) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // skipNext is atomic: the reminder and its alarm are as they were.
                return Results.error(
                    "internal",
                    "Something went wrong skipping that reminder, so nothing changed.",
                    e.message,
                    toolLine(Fixed.SKIP_FAILED),
                )
            }
        return when (res) {
            ReminderEngine.SkipResult.NotFound -> noUniqueMatch(Match.None)
            is ReminderEngine.SkipResult.Ended ->
                Results.success(
                    "Skipped $described. That was the last one, so the reminder is now cancelled.",
                    r.toJson(zone).put("cancelled", true).put("scope", Scope.NEXT.wire),
                    ToolText.SkippedLast(engine.displayOf(r)),
                )
            is ReminderEngine.SkipResult.Skipped ->
                Results.success(
                    "Skipped the next one. Your reminder is now ${engine.describe(res.next)}.",
                    res.next
                        .toJson(zone)
                        .put("skipped_at_epoch_ms", r.triggerAtMillis)
                        .put("scope", Scope.NEXT.wire),
                    ToolText.SkippedNext(engine.displayOf(res.next)),
                )
        }
    }
}
