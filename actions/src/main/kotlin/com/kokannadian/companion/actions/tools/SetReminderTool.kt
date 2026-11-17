package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optLongStrict
import com.kokannadian.companion.actions.internal.optStringStrict
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.platform.DevicePermissions
import com.kokannadian.companion.actions.platform.ExactAlarmPromptMemory
import com.kokannadian.companion.actions.reminders.ExactAccessWatcher
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.text.InexactReminderCopy
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/** Parsed, validated set_reminder args. */
data class SetReminderArgs(
    val text: String,
    /** The first occurrence (for a repeating reminder: the first date on or after `at` that fits the rule). */
    val triggerAt: Instant,
    val repeat: Repeat,
    /** Repeating: the series' first local date-time ([Reminder.anchor]); null for one-time. */
    val anchor: LocalDateTime? = null,
) {
    companion object {
        const val MAX_TEXT = 500

        /** An `at` up to this far in the past (model/parse latency) fires right away instead of failing. */
        const val PAST_GRACE_MS = 60_000L
        const val SOON_MS = 5_000L

        /**
         * `text` (alias `message`) is required; exactly one of `at` (alias `time`, ISO-8601) or `in_minutes`.
         * @throws InvalidArgsException
         */
        internal fun parse(
            argsJson: String,
            now: Instant,
            zone: ZoneId,
        ): SetReminderArgs {
            val o = parseArgs(argsJson)
            val text =
                o.optText(MAX_TEXT, "text", "message")
                    ?: throw InvalidArgsException("What should I remind you about?", "text is required")
            val at = o.optStringStrict("at", "time")?.takeIf { it.isNotBlank() }
            val inMinutes = o.optLongStrict("in_minutes")
            if (at != null && inMinutes != null) {
                throw InvalidArgsException(
                    "Give me either a time or a number of minutes, not both.",
                    "at and in_minutes are mutually exclusive",
                )
            }
            val trigger =
                when {
                    inMinutes != null -> {
                        if (inMinutes < 1 || inMinutes > ReminderTime.MAX_IN_MINUTES) {
                            throw InvalidArgsException(
                                "I can set reminders from 1 minute to 1 year ahead.",
                                "in_minutes out of range: $inMinutes",
                            )
                        }
                        ReminderTime.inMinutes(now, inMinutes)
                    }
                    at != null -> {
                        val t =
                            ReminderTime.parseIso(at, zone)
                                ?: throw InvalidArgsException("I couldn't understand that time.", "at is not ISO-8601: $at")
                        when {
                            t.isAfter(now) -> Unit
                            now.toEpochMilli() - t.toEpochMilli() <= PAST_GRACE_MS -> return planned(text, now.plusMillis(SOON_MS), o, zone)
                            else -> throw InvalidArgsException(
                                "That time has already passed.",
                                "at is in the past: $at",
                                toolLine(Fixed.TIME_PASSED),
                            )
                        }
                        if (t.isAfter(ReminderTime.inMinutes(now, ReminderTime.MAX_IN_MINUTES.toLong()))) {
                            throw InvalidArgsException("I can set reminders up to 1 year ahead.", "at more than a year ahead: $at")
                        }
                        t
                    }
                    else -> throw InvalidArgsException("When should I remind you?", "at or in_minutes is required")
                }
            return planned(text, trigger, o, zone)
        }

        private fun planned(
            text: String,
            at: Instant,
            o: JSONObject,
            zone: ZoneId,
        ): SetReminderArgs {
            val rule = RepeatArg.parse(o.opt("repeat"))
            val plan = RepeatArg.plan(at, rule, zone)
            return SetReminderArgs(text, plan.triggerAt, rule, plan.anchor)
        }
    }
}

/**
 * set_reminder: AlarmManager alarm -> [com.kokannadian.companion.actions.reminders.ReminderReceiver] -> notification.
 *
 * Permission order (each returned via [ToolResult.needsPermission], nothing scheduled):
 * 1. POST_NOTIFICATIONS on API 33+ if not granted (a reminder you can't see is useless).
 * 2. SCHEDULE_EXACT_ALARM on API 31+ if exact alarms aren't allowed, **only the first time** ([ExactAlarmPromptMemory]).
 *    After that (granted or not) we schedule: exact if allowed, else inexact with an [InexactReminderCopy.DELAY] note
 *    (an inexact setAndAllowWhileIdle alarm can be deferred up to ~1 h on Android 12+, more in Doze).
 */
class SetReminderTool(
    private val engine: ReminderEngine,
    private val permissions: DevicePermissions,
    private val exactPrompt: ExactAlarmPromptMemory,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val watcher: ExactAccessWatcher? = null,
    /** The launcher label, i.e. :app's @string/app_name (never hardcoded: the store name isn't final). */
    private val appName: () -> String = { "this app" },
) : CompanionTool {
    override val name = ToolNames.SET_REMINDER
    override val description =
        "Remind the user about something with a phone notification, " +
            "either at a date/time (`at`, ISO-8601 local) or in N minutes (`in_minutes`). " +
            "Optional `repeat` makes it recurring (daily, weekdays, weekly on chosen days, monthly; optional interval " +
            "(2 = every other day/week/month), until / count)."
    override val allowsAutoApprove = true

    override fun approvalSummary(argsJson: String): String =
        summaryOr("set a reminder") {
            val clock = engine.clock
            val now = clock.instant()
            val a = SetReminderArgs.parse(argsJson, now, clock.zone)
            val minutes = parseArgs(argsJson).optLongStrict("in_minutes")
            val whenText =
                if (minutes != null) {
                    "in $minutes minute" + (if (minutes == 1L) "" else "s")
                } else {
                    "for " + ReminderTime.describe(a.triggerAt, now, clock.zone)
                }
            val whenFinal =
                if (a.repeat.isRepeating &&
                    minutes == null
                ) {
                    "for " + ReminderTime.describe(a.triggerAt, now, clock.zone)
                } else {
                    whenText
                }
            "set a reminder ${quoteForCard(a.text)} $whenFinal${ReminderTime.describeRepeat(a.repeat, a.anchor)}"
        }

    override val parametersJsonSchema =
        """
        {"type":"object","properties":{
        "text":{"type":"string","minLength":1,"maxLength":500,"description":"What to remind the user about, e.g. \"call mom\""},
        "at":{"type":"string","description":"ISO-8601 local date-time, e.g. 2026-10-25T17:00 (device time zone); offsets also accepted"},
        "in_minutes":{"type":"integer","minimum":1,"maximum":525600,"description":"Minutes from now; use instead of at"},
        "repeat":${RepeatArg.SCHEMA}
        },"required":["text"]}
        """.trimIndent().replace("\n", "")

    /** Writes user-visible text, so who asked matters: only [invoke] with a [CallOrigin] runs (ToolRegistry passes it). */
    override suspend fun invoke(argsJson: String): ToolResult =
        Results.error("internal", "Something went wrong. Please try again.", "call origin missing")

    override suspend fun invoke(
        argsJson: String,
        origin: CallOrigin,
    ): ToolResult {
        val clock = engine.clock
        val now = clock.instant()
        val args =
            try {
                SetReminderArgs.parse(argsJson, now, clock.zone)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        // Notice a grant/revoke of exact-alarm access since last time (re-arms stored reminders, resets the ask-once flag).
        if (watcher != null) {
            try {
                withContext(io) { watcher.check() }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // Best effort: never let bookkeeping block setting the reminder.
            }
        }
        if (!permissions.canPostNotifications()) {
            return Results.needsPermission(
                AndroidPermissionNames.POST_NOTIFICATIONS,
                "I need permission to show notifications so your reminder can pop up.",
                display = toolLine(Fixed.NOTIFICATIONS_PERMISSION),
            )
        }
        // Switched off in Settings (any API level, incl. 26-32 where there's no runtime permission): no dialog can fix it,
        // so needsPermission names the app's notification settings page; the chat card opens it and retries once.
        if (!permissions.notificationsEnabled()) {
            return Results.needsPermission(
                AndroidPermissionNames.APP_NOTIFICATION_SETTINGS,
                "Notifications are turned off for this app in Settings, so I can't show reminders. Nothing was saved.",
                error = "notifications_disabled",
                display = toolLine(Fixed.NOTIFICATIONS_OFF),
            )
        }
        // Only the Reminders channel is off (the app's switch is on): point at that channel's own settings page.
        if (!permissions.reminderChannelEnabled()) {
            return Results.needsPermission(
                AndroidPermissionNames.CHANNEL_NOTIFICATION_SETTINGS,
                // Same words as PersonaLines.REMINDERS_CHANNEL_OFF (pinned by NotificationsRetryCopyTest); nothing was saved.
                "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. " +
                    "If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again.",
                error = "reminders_channel_disabled",
                display = toolLine(Fixed.REMINDERS_CHANNEL_OFF),
            )
        }
        if (permissions.sdkInt >= AndroidPermissionNames.API_S && !permissions.canScheduleExactAlarms() && !exactPrompt.alreadyAsked()) {
            exactPrompt.markAsked()
            return Results.needsPermission(
                AndroidPermissionNames.SCHEDULE_EXACT_ALARM,
                "Allow alarms & reminders so your reminder goes off right on time.",
                display = toolLine(Fixed.EXACT_ALARMS_ASK),
            )
        }
        val reminder =
            Reminder(
                newId(),
                args.text,
                args.triggerAt.toEpochMilli(),
                args.repeat,
                now.toEpochMilli(),
                zoneId = if (args.repeat.isRepeating) clock.zone.id else null,
                anchor = args.anchor,
                aiWritten = origin == CallOrigin.MODEL,
            )
        val exact =
            try {
                withContext(io) { engine.add(reminder) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // engine.add is all-or-nothing: nothing was saved or scheduled.
                return Results.error(
                    "internal",
                    "I couldn't schedule that reminder, so I didn't save it. Please try again.",
                    e.message,
                    toolLine(Fixed.SCHEDULE_FAILED),
                )
            }
        val whenText = ReminderTime.describe(args.triggerAt, now, clock.zone)
        val msg =
            buildString {
                append("Reminder set: \"").append(args.text).append("\" at ").append(whenText)
                append(ReminderTime.describeRepeat(args.repeat, args.anchor)).append('.')
                if (!exact) {
                    append(" Without the Alarms & reminders permission it ")
                    append(InexactReminderCopy.DELAY)
                    append(": turn it on for ")
                    append(appName()).append(" in Settings to make it on time.")
                }
            }
        val display =
            ToolText.ReminderSet(
                args.text,
                args.triggerAt.toEpochMilli(),
                if (args.repeat.isRepeating) ToolText.Rule(args.repeat, args.anchor) else null,
                now.toEpochMilli(),
                clock.zone.id,
                if (exact) null else appName(),
            )
        return Results.success(msg, reminder.toJson(clock.zone).put("exact", exact), display)
    }
}
