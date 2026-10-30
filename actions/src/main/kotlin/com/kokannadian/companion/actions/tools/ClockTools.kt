package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.apps.KnownApps
import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optIntStrict
import com.kokannadian.companion.actions.internal.optLongStrict
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.platform.IntentLauncher
import com.kokannadian.companion.actions.platform.IntentSpec
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import org.json.JSONObject

/** android.provider.AlarmClock constants (compile-time strings, listed here so tests don't need android.jar). */
internal object AlarmClockApi {
    const val ACTION_SET_ALARM = "android.intent.action.SET_ALARM"
    const val ACTION_SET_TIMER = "android.intent.action.SET_TIMER"
    const val EXTRA_HOUR = "android.intent.extra.alarm.HOUR"
    const val EXTRA_MINUTES = "android.intent.extra.alarm.MINUTES"
    const val EXTRA_MESSAGE = "android.intent.extra.alarm.MESSAGE"
    const val EXTRA_LENGTH = "android.intent.extra.alarm.LENGTH"
    const val EXTRA_SKIP_UI = "android.intent.extra.alarm.SKIP_UI"
    const val MAX_TIMER_SECONDS = 86_400
}

data class SetAlarmArgs(
    val hour: Int,
    val minute: Int,
    val label: String?,
) {
    companion object {
        internal fun parse(argsJson: String): SetAlarmArgs {
            val o = parseArgs(argsJson)
            val hour = o.optIntStrict("hour") ?: throw InvalidArgsException("What time should the alarm be?", "hour is required")
            val minute = o.optIntStrict("minute", "minutes") ?: 0
            if (hour !in 0..23) throw InvalidArgsException("The hour should be between 0 and 23.", "hour out of range: $hour")
            if (minute !in 0..59) throw InvalidArgsException("The minute should be between 0 and 59.", "minute out of range: $minute")
            return SetAlarmArgs(hour, minute, o.optText(100, "label"))
        }
    }
}

/** set_alarm: AlarmClock.ACTION_SET_ALARM with EXTRA_SKIP_UI, handled by the phone's clock app. */
class SetAlarmTool(
    private val launcher: IntentLauncher,
) : CompanionTool {
    override val name = ToolNames.SET_ALARM
    override val description = "Set an alarm in the phone's clock app at a time of day (24-hour hour and minute)."
    override val allowsAutoApprove = true

    override fun approvalSummary(argsJson: String): String =
        summaryOr("set an alarm") {
            val a = SetAlarmArgs.parse(argsJson)
            val h12 = if (a.hour % 12 == 0) 12 else a.hour % 12
            "set an alarm for %d:%02d %s".format(h12, a.minute, if (a.hour < 12) "AM" else "PM") +
                (a.label?.let { " (${quoteForCard(it, 40)})" } ?: "")
        }

    override val parametersJsonSchema =
        """{"type":"object","properties":{"hour":{"type":"integer","minimum":0,"maximum":23},""" +
            """"minute":{"type":"integer","minimum":0,"maximum":59},"label":{"type":"string","maxLength":100}},"required":["hour","minute"]}"""

    override suspend fun invoke(argsJson: String): ToolResult {
        val a =
            try {
                SetAlarmArgs.parse(argsJson)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        val spec = spec(a)
        val time = "%d:%02d".format(a.hour, a.minute)
        return when (launcher.launch(spec)) {
            LaunchOutcome.LAUNCHED ->
                Results.success(
                    "Alarm set for $time" + (a.label?.let { " ($it)" } ?: "") + ".",
                    JSONObject().put("hour", a.hour).put("minute", a.minute).put("label", a.label ?: JSONObject.NULL),
                )
            LaunchOutcome.NO_HANDLER ->
                GetAppArgs.noHandler(
                    "I couldn't find a clock app that can set alarms.",
                    KnownApps.CLOCK,
                    name,
                    argsJson,
                )
            LaunchOutcome.FAILED ->
                Results.error(
                    "internal",
                    "The clock app didn't accept that alarm, so no alarm was set. You can set it in the Clock app.",
                )
        }
    }

    internal fun spec(a: SetAlarmArgs) =
        IntentSpec(
            action = AlarmClockApi.ACTION_SET_ALARM,
            extras =
                buildMap {
                    put(AlarmClockApi.EXTRA_HOUR, a.hour)
                    put(AlarmClockApi.EXTRA_MINUTES, a.minute)
                    put(AlarmClockApi.EXTRA_SKIP_UI, true)
                    a.label?.let { put(AlarmClockApi.EXTRA_MESSAGE, it) }
                },
        )
}

data class StartTimerArgs(
    val seconds: Int,
    val label: String?,
) {
    companion object {
        internal fun parse(argsJson: String): StartTimerArgs {
            val o = parseArgs(argsJson)
            val seconds =
                o.optLongStrict("seconds")
                    ?: o.optLongStrict("minutes")?.let { it * 60 }
                    ?: throw InvalidArgsException("How long should the timer run?", "seconds is required")
            if (seconds < 1 || seconds > AlarmClockApi.MAX_TIMER_SECONDS) {
                throw InvalidArgsException("Timers can run from 1 second to 24 hours.", "seconds out of range: $seconds")
            }
            return StartTimerArgs(seconds.toInt(), o.optText(100, "label"))
        }
    }
}

/** start_timer: AlarmClock.ACTION_SET_TIMER with EXTRA_SKIP_UI, handled by the phone's clock app. */
class StartTimerTool(
    private val launcher: IntentLauncher,
) : CompanionTool {
    override val name = ToolNames.START_TIMER
    override val description = "Start a countdown timer in the phone's clock app."
    override val allowsAutoApprove = true

    override fun approvalSummary(argsJson: String): String =
        summaryOr("start a timer") {
            val a = StartTimerArgs.parse(argsJson)
            "start a timer for ${describeSeconds(a.seconds)}" + (a.label?.let { " (${quoteForCard(it, 40)})" } ?: "")
        }

    override val parametersJsonSchema =
        """{"type":"object","properties":{"seconds":{"type":"integer","minimum":1,"maximum":86400},""" +
            """"label":{"type":"string","maxLength":100}},"required":["seconds"]}"""

    override suspend fun invoke(argsJson: String): ToolResult {
        val a =
            try {
                StartTimerArgs.parse(argsJson)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        return when (launcher.launch(spec(a))) {
            LaunchOutcome.LAUNCHED ->
                Results.success(
                    "Timer started for ${describeSeconds(a.seconds)}" + (a.label?.let { " ($it)" } ?: "") + ".",
                    JSONObject().put("seconds", a.seconds).put("label", a.label ?: JSONObject.NULL),
                )
            LaunchOutcome.NO_HANDLER ->
                GetAppArgs.noHandler(
                    "I couldn't find a clock app that can run timers.",
                    KnownApps.CLOCK,
                    name,
                    argsJson,
                )
            LaunchOutcome.FAILED ->
                Results.error(
                    "internal",
                    "The clock app didn't accept that timer, so no timer is running. You can start it in the Clock app.",
                )
        }
    }

    internal fun spec(a: StartTimerArgs) =
        IntentSpec(
            action = AlarmClockApi.ACTION_SET_TIMER,
            extras =
                buildMap {
                    put(AlarmClockApi.EXTRA_LENGTH, a.seconds)
                    put(AlarmClockApi.EXTRA_SKIP_UI, true)
                    a.label?.let { put(AlarmClockApi.EXTRA_MESSAGE, it) }
                },
        )

    internal companion object {
        fun describeSeconds(s: Int): String {
            val h = s / 3600
            val m = (s % 3600) / 60
            val sec = s % 60
            return listOfNotNull(
                h.takeIf { it > 0 }?.let { "$it hour" + if (it == 1) "" else "s" },
                m.takeIf { it > 0 }?.let { "$it minute" + if (it == 1) "" else "s" },
                sec.takeIf { it > 0 }?.let { "$it second" + if (it == 1) "" else "s" },
            ).joinToString(" ")
        }
    }
}
