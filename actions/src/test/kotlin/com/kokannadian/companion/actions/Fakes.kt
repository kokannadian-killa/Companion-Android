package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.notes.NoteStore
import com.kokannadian.companion.actions.platform.AppCatalog
import com.kokannadian.companion.actions.platform.AppEntry
import com.kokannadian.companion.actions.platform.DevicePermissions
import com.kokannadian.companion.actions.platform.ExactAlarmPromptMemory
import com.kokannadian.companion.actions.platform.IntentLauncher
import com.kokannadian.companion.actions.platform.IntentSpec
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderNotifier
import com.kokannadian.companion.actions.reminders.ReminderScheduler
import com.kokannadian.companion.actions.reminders.ReminderStore
import org.json.JSONObject
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Thursday 2026-10-29 14:00 in America/Edmonton (matches IntentParserTest's fixed clock). */
val TEST_ZONE: ZoneId = ZoneId.of("America/Edmonton")
val TEST_NOW: Instant =
    java.time.LocalDateTime
        .of(2026, 10, 29, 14, 0)
        .atZone(TEST_ZONE)
        .toInstant()

class MutableClock(
    var now: Instant = TEST_NOW,
    /** Mutable so tests can simulate a time-zone change (like DeviceClock following ZoneId.systemDefault()). */
    var zone0: ZoneId = TEST_ZONE,
) : Clock() {
    override fun getZone(): ZoneId = zone0

    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)

    override fun instant(): Instant = now
}

class FakePermissions(
    override var sdkInt: Int = 35,
    var postNotifications: Boolean = true,
    var enabled: Boolean = true,
    var exact: Boolean = true,
    /** The "Reminders" notification channel isn't blocked. */
    var channel: Boolean = true,
) : DevicePermissions {
    override fun canPostNotifications() = postNotifications

    override fun notificationsEnabled() = enabled

    override fun canScheduleExactAlarms() = exact

    override fun reminderChannelEnabled() = channel
}

class FakePromptMemory(
    var asked: Boolean = false,
    var last: Boolean? = null,
) : ExactAlarmPromptMemory {
    override fun alreadyAsked() = asked

    override fun markAsked() {
        asked = true
    }

    override fun reset() {
        asked = false
    }

    override fun lastKnownExact() = last

    override fun setLastKnownExact(exact: Boolean) {
        last = exact
    }
}

class FakeLauncher(
    var outcome: (IntentSpec) -> LaunchOutcome = { LaunchOutcome.LAUNCHED },
) : IntentLauncher {
    val launched = mutableListOf<IntentSpec>()

    override fun launch(spec: IntentSpec): LaunchOutcome = outcome(spec).also { if (it == LaunchOutcome.LAUNCHED) launched += spec }
}

class FakeCatalog(
    var apps: List<AppEntry> = DEFAULT_APPS,
) : AppCatalog {
    val launched = mutableListOf<String>()

    /** What [launch] reports (only LAUNCHED records the package in [launched]). */
    var outcome: LaunchOutcome = LaunchOutcome.LAUNCHED

    override fun launchableApps() = apps

    override fun launch(packageName: String): LaunchOutcome {
        if (outcome == LaunchOutcome.LAUNCHED) launched += packageName
        return outcome
    }

    companion object {
        val DEFAULT_APPS =
            listOf(
                AppEntry("Spotify", "com.spotify.music"),
                AppEntry("Camera", "com.android.camera"),
                AppEntry("Chrome", "com.android.chrome"),
                AppEntry("Messages", "com.google.android.apps.messaging"),
                AppEntry("Google Maps", "com.google.android.apps.maps"),
                AppEntry("YouTube", "com.google.android.youtube"),
                AppEntry("YouTube Music", "com.google.android.apps.youtube.music"),
                AppEntry("Clock", "com.google.android.deskclock"),
            )
    }
}

class InMemoryReminderStore : ReminderStore {
    val map = LinkedHashMap<String, Reminder>()

    /** Non-null: [remove] throws this (disk full / write error). */
    var failRemove: RuntimeException? = null

    override fun all() = map.values.toList()

    override fun get(id: String) = map[id]

    override fun upsert(reminder: Reminder) {
        map[reminder.id] = reminder
    }

    override fun remove(id: String): Boolean {
        failRemove?.let { throw it }
        return map.remove(id) != null
    }
}

class FakeScheduler(
    var exact: Boolean = true,
) : ReminderScheduler {
    val scheduled = LinkedHashMap<String, Long>()

    /** Non-null: [schedule] throws this (AlarmManager refused, e.g. the 500-alarm limit or a SecurityException). */
    var failSchedule: ((Reminder) -> RuntimeException?)? = null

    /** Non-null: [cancel] throws this. */
    var failCancel: RuntimeException? = null

    override fun schedule(
        reminder: Reminder,
        atMillis: Long,
    ): Boolean {
        failSchedule?.invoke(reminder)?.let { throw it }
        scheduled[reminder.id] = atMillis
        return exact
    }

    override fun cancel(id: String) {
        failCancel?.let { throw it }
        scheduled.remove(id)
    }
}

class FakeNotifier(
    var result: Boolean = true,
) : ReminderNotifier {
    val shown = mutableListOf<Reminder>()

    /** Reminders actually shown (result=true). */
    val delivered = mutableListOf<Reminder>()

    /** Reminders shown with missed=true ("Missed reminder"). */
    val shownMissed = mutableListOf<Reminder>()

    /** Ids whose notification was dismissed (Snooze / Done). */
    val dismissed = mutableListOf<String>()

    override fun show(
        reminder: Reminder,
        missed: Boolean,
    ): Boolean {
        if (result) delivered += reminder
        shown += reminder
        if (missed) shownMissed += reminder
        return result
    }

    override fun dismiss(id: String) {
        dismissed += id
    }
}

class InMemoryNoteStore : NoteStore {
    val notes = mutableListOf<Note>()

    override fun add(note: Note) {
        notes += note
    }

    override fun all() = notes.toList()

    override fun remove(id: String): Note? = notes.firstOrNull { it.id == id }?.also { notes.remove(it) }
}

/** A full graph of fakes, as ActionsGraph.get(context) builds with real Android pieces. */
class TestGraph(
    val clock: MutableClock = MutableClock(),
    val permissions: FakePermissions = FakePermissions(),
    val prompt: FakePromptMemory = FakePromptMemory(),
    val launcher: FakeLauncher = FakeLauncher(),
    val catalog: FakeCatalog = FakeCatalog(),
    val store: InMemoryReminderStore = InMemoryReminderStore(),
    val scheduler: FakeScheduler = FakeScheduler(),
    val notifier: FakeNotifier = FakeNotifier(),
    val notes: InMemoryNoteStore = InMemoryNoteStore(),
) {
    val log = mutableListOf<String>()
    val engine = ReminderEngine(store, scheduler, notifier, clock) { log += it }
    val graph = ActionsGraph(engine, permissions, prompt, launcher, catalog, notes, clock)
}

fun String.json() = JSONObject(this)

fun Instant.utc(): String = atOffset(ZoneOffset.UTC).toString()
