package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.apps.KnownApps
import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.platform.IntentLauncher
import com.kokannadian.companion.actions.platform.IntentSpec
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import org.json.JSONObject
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** android.provider.CalendarContract constants used by the insert intent. */
internal object CalendarApi {
    const val ACTION_INSERT = "android.intent.action.INSERT"
    const val EVENTS_URI = "content://com.android.calendar/events"
    const val EXTRA_BEGIN = "beginTime"
    const val EXTRA_END = "endTime"
    const val TITLE = "title"
    const val LOCATION = "eventLocation"
    const val DESCRIPTION = "description"
}

data class CalendarEventArgs(
    val title: String,
    val start: Instant,
    val end: Instant,
    val location: String?,
    val description: String?,
) {
    companion object {
        val DEFAULT_LENGTH: Duration = Duration.ofHours(1)

        internal fun parse(
            argsJson: String,
            clock: Clock,
        ): CalendarEventArgs {
            val o = parseArgs(argsJson)
            val title = o.optText(200, "title") ?: throw InvalidArgsException("What should I call the event?", "title is required")
            val startRaw = o.optText(64, "start") ?: throw InvalidArgsException("When is the event?", "start is required")
            val start =
                ReminderTime.parseIso(startRaw, clock.zone)
                    ?: throw InvalidArgsException("I couldn't understand that start time.", "start is not ISO-8601: $startRaw")
            val end =
                o.optText(64, "end")?.let { raw ->
                    ReminderTime.parseIso(raw, clock.zone)
                        ?: throw InvalidArgsException("I couldn't understand that end time.", "end is not ISO-8601: $raw")
                } ?: start.plus(DEFAULT_LENGTH)
            if (!end.isAfter(start)) throw InvalidArgsException("The event has to end after it starts.", "end <= start")
            return CalendarEventArgs(title, start, end, o.optText(200, "location"), o.optText(2000, "description", "notes"))
        }
    }
}

/**
 * add_calendar_event: opens the calendar app's "new event" screen pre-filled (CalendarContract ACTION_INSERT),
 * so no calendar permission is needed. The user taps Save there; ok=true means the editor opened (data.saved=false).
 */
class AddCalendarEventTool(
    private val launcher: IntentLauncher,
    private val clock: Clock,
) : CompanionTool {
    override val name = ToolNames.ADD_CALENDAR_EVENT
    override val description = "Add an event to the user's calendar (opens the calendar app pre-filled for them to save)."
    override val requiresConfirmation = true

    // allowsAutoApprove stays false: calendar writes always ask (ToolNames.NEVER_AUTO_APPROVE).

    override fun approvalSummary(argsJson: String): String =
        // "open … filled in", never "add": ACTION_INSERT only opens the calendar app; the user taps Save there.
        // Args it can't read get the same words as Maya's prompt for them: "open your calendar with a new event filled in".
        summaryOr(CalendarText.summary(null, null, null)) {
            val a = CalendarEventArgs.parse(argsJson, clock)
            CalendarText.summary(a.title, whenText(a), a.location)
        }

    override val parametersJsonSchema =
        """{"type":"object","properties":{"title":{"type":"string","maxLength":200},""" +
            """"start":{"type":"string","description":"ISO-8601 local date-time"},""" +
            """"end":{"type":"string","description":"ISO-8601 local date-time; default start + 1 hour"},""" +
            """"location":{"type":"string","maxLength":200},"description":{"type":"string","maxLength":2000}},"required":["title","start"]}"""

    /** "3:00 PM tomorrow" in the clock's zone and the copy's locale, the same words Maya's prompt uses ([CalendarText.describeWhen]). */
    private fun whenText(a: CalendarEventArgs): String =
        CalendarText.describeWhen(a.start.atZone(clock.zone).toLocalDateTime(), clock.instant().atZone(clock.zone).toLocalDate())

    override suspend fun invoke(argsJson: String): ToolResult {
        val a =
            try {
                CalendarEventArgs.parse(argsJson, clock)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        return when (launcher.launch(spec(a))) {
            LaunchOutcome.LAUNCHED -> {
                Results.success(
                    CalendarText.result(a.title, whenText(a), a.location),
                    JSONObject()
                        .put("title", a.title)
                        .put(
                            "start",
                            a.start
                                .atZone(clock.zone)
                                .toOffsetDateTime()
                                .toString(),
                        ).put(
                            "end",
                            a.end
                                .atZone(clock.zone)
                                .toOffsetDateTime()
                                .toString(),
                        ).put("location", a.location ?: JSONObject.NULL)
                        .put("opened_editor", true)
                        .put("saved", false),
                )
            }
            LaunchOutcome.NO_HANDLER ->
                GetAppArgs.noHandler(
                    "I couldn't find a calendar app on this phone.",
                    KnownApps.CALENDAR,
                    name,
                    argsJson,
                    toolLine(Fixed.NO_CALENDAR_APP),
                )
            LaunchOutcome.FAILED ->
                Results.error(
                    "internal",
                    "The calendar app didn't open, so nothing was added. You can add the event in your calendar app.",
                    display = toolLine(Fixed.CALENDAR_DIDNT_OPEN),
                )
        }
    }

    internal fun spec(a: CalendarEventArgs) =
        IntentSpec(
            action = CalendarApi.ACTION_INSERT,
            data = CalendarApi.EVENTS_URI,
            extras =
                buildMap {
                    put(CalendarApi.TITLE, a.title)
                    put(CalendarApi.EXTRA_BEGIN, a.start.toEpochMilli())
                    put(CalendarApi.EXTRA_END, a.end.toEpochMilli())
                    a.location?.let { put(CalendarApi.LOCATION, it) }
                    a.description?.let { put(CalendarApi.DESCRIPTION, it) }
                },
        )
}
