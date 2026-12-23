package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.ActionsStartup
import com.kokannadian.companion.actions.notes.JsonFileNoteStore
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

/**
 * Upgrade from the two released builds: their on-disk data (src/test/resources/upgrade/<tag>/) goes into filesDir and
 * their SharedPreferences are set, then BOOT_COMPLETED and MY_PACKAGE_REPLACED reach the real [RescheduleReceiver]
 * and the real graph (store, scheduler, notifier).
 *
 * The fixtures are the exact shape `JsonFileReminderStore` / `Reminder.toStorageJson` / `Repeat.toJsonOrNull` wrote at
 * v0.0.1-2e5fd46 (2e5fd462) and v0.0.1-be0577f (be0577ff): one compact line, `{"version":2,"reminders":[...]}`, keys
 * in that order, optional keys only when set (`zone`, `missed`, `anchor`, `occurrence` != 1, `snooze_at_epoch_ms`,
 * `ai_written`). 2e5fd46 has no `interval` (added in be0577f, written only when > 1). Notes: `companion_notes.json`
 * v1, unchanged in both. Times are tokens filled in relative to now: `@@ms:+N@@` (epoch ms), `@@local:+N@@` (the
 * device-zone LocalDateTime, as `anchor`), `@@date:+N@@` (a LocalDate, as `until`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class UpgradeDataRobolectricTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val am: AlarmManager = app.getSystemService(AlarmManager::class.java)
    private val zone = ZoneId.of("America/Regina") // no DST: day offsets stay exact
    private var savedTz: TimeZone? = null

    /** Fixture "now", on a whole minute so anchors read like the tool wrote them ("…T08:00"). */
    private val base = (System.currentTimeMillis() / 60_000 + 1) * 60_000

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        ShadowAlarmManager.reset()
        savedTz = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        if (Build.VERSION.SDK_INT >= 31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun tearDown() {
        ActionsGraph.resetForTests()
        savedTz?.let { TimeZone.setDefault(it) }
        File(app.filesDir, JsonFileReminderStore.FILE_NAME).delete()
        File(app.filesDir, JsonFileNoteStore.FILE_NAME).delete()
    }

    // ---- fixtures ----

    private fun fill(raw: String): String =
        Regex("@@(ms|local|date):([+-]\\d+)@@").replace(raw) { m ->
            val at = Instant.ofEpochMilli(base + m.groupValues[2].toLong())
            when (m.groupValues[1]) {
                "ms" -> at.toEpochMilli().toString()
                "local" -> LocalDateTime.ofInstant(at, zone).toString()
                else -> at.atZone(zone).toLocalDate().toString()
            }
        }

    private fun resource(path: String): String =
        checkNotNull(javaClass.classLoader!!.getResource(path)) { "missing fixture $path" }.readText()

    /** Puts [tag]'s files and prefs where that build kept them; returns the reminders as it stored them. */
    private fun installOldBuildData(
        tag: String,
        exactLastKnown: Boolean = true,
    ): List<Reminder> {
        val reminders = fill(resource("upgrade/$tag/companion_reminders.json"))
        File(app.filesDir, JsonFileReminderStore.FILE_NAME).writeText(reminders)
        File(app.filesDir, JsonFileNoteStore.FILE_NAME).writeText(fill(resource("upgrade/$tag/companion_notes.json")))
        // Same prefs files and keys in both builds (PrefsExactAlarmPromptMemory, PrefsPendingResumeStore, CompanionNameMirror).
        app.getSharedPreferences("companion_actions", Context.MODE_PRIVATE).edit {
            putBoolean("exact_alarm_prompted", true)
            putBoolean("exact_alarm_last_known", exactLastKnown)
        }
        val resume =
            JSONObject()
                .put("tool", "open_app")
                .put("args", "{\"app\":\"Spotify\"}")
                .put("app", "Spotify")
                .put("package", "com.spotify.music")
                .put("saved_at", base - 60_000)
        app.getSharedPreferences("companion_get_app", Context.MODE_PRIVATE).edit { putString("pending_resume", resume.toString()) }
        app.getSharedPreferences(CompanionNameMirror.PREFS, Context.MODE_PRIVATE).edit { putString(CompanionNameMirror.KEY_NAME, "Maya") }
        val arr = JSONObject(reminders).getJSONArray("reminders")
        return (0 until arr.length()).map { Reminder.fromStorageJson(arr.getJSONObject(it)) }
    }

    // ---- helpers ----

    /**
     * AlarmManager forgets every alarm on a reboot. ShadowAlarmManager.reset() also puts the JVM default time zone back
     * to the one it saved when the class loaded, i.e. the host's zone (UTC on CI), which would undo setUp's Regina and
     * look like a trip to UTC: rescheduleAll would then move every repeating reminder to its Regina wall-clock time in
     * UTC. A real reboot keeps the phone's zone, so restore it. [hostZone] is for the regression cases: it sets the
     * zone reset() would leave on a host in that zone, before Regina is restored.
     */
    private fun forgetAlarmsAsOnReboot(hostZone: String? = null) {
        ShadowAlarmManager.reset()
        // Stands in for a host whose zone isn't Regina: reset() leaves the host zone as the default.
        if (hostZone != null) TimeZone.setDefault(TimeZone.getTimeZone(hostZone))
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
    }

    private fun broadcast(action: String) = RescheduleReceiver().onReceive(app, Intent(action))

    private fun primaries(): Map<String, Long> =
        shadowOf(am)
            .scheduledAlarms
            .map { shadowOf(it.operation).savedIntent.data.toString() to it.triggerAtMs }
            .filter { it.first.startsWith("companion-reminder://") }
            .associate { it.first.removePrefix("companion-reminder://") to it.second }

    private fun stored(): Map<String, Reminder> =
        ActionsGraph
            .get(app)
            .reminderEngine.store
            .all()
            .associateBy { it.id }

    /**
     * Every reminder is armed once: a future one at its next fire time, a past-due one [ReminderEngine.OVERDUE_DELAY_MS]
     * after the reschedule.
     */
    private fun assertArmed(
        old: List<Reminder>,
        from: Long,
        to: Long,
    ) {
        val armed = primaries()
        assertEquals("one primary alarm per reminder", old.map { it.id }.toSet(), armed.keys)
        assertEquals(
            "no duplicates",
            old.size,
            shadowOf(am).scheduledAlarms.count {
                shadowOf(it.operation)
                    .savedIntent.data
                    .toString()
                    .startsWith("companion-reminder://")
            },
        )
        for (r in old) {
            val at = armed.getValue(r.id)
            if (r.nextFireMillis > to) {
                assertEquals("${r.id} at its next fire time", r.nextFireMillis, at)
            } else {
                assertTrue(
                    "${r.id} past due: once, shortly after the reschedule ($at)",
                    at in from + ReminderEngine.OVERDUE_DELAY_MS..to + ReminderEngine.OVERDUE_DELAY_MS,
                )
            }
        }
    }

    /** Nothing lost or changed, except that a reminder stored without a zone adopts the device zone. */
    private fun assertDataKept(old: List<Reminder>) {
        val now = stored()
        assertEquals(old.map { it.id }.toSet(), now.keys)
        for (r in old) {
            val expected = if (r.repeat.isRepeating && r.zoneId == null) r.copy(zoneId = zone.id) else r
            assertEquals(r.id, expected, now.getValue(r.id))
        }
        val g = ActionsGraph.get(app)
        assertEquals(
            listOf("n1", "n2"),
            g.notes
                .all()
                .map { it.id }
                .sorted(),
        )
        assertNotNull("get_app's remembered request survives", g.pendingResume.get())
        // Current rule (ExactAccessWatcher.check): seeing exact access granted (API 31+) resets the ask-once prompt, so a
        // later revoke explains itself again; otherwise the old "already asked" is kept. The access state is recorded.
        val exactNow = Build.VERSION.SDK_INT < 31 || g.permissions.canScheduleExactAlarms()
        assertEquals(!(Build.VERSION.SDK_INT >= 31 && exactNow), g.exactAlarmPrompt.alreadyAsked())
        if (Build.VERSION.SDK_INT >= 31) assertEquals(exactNow, g.exactAlarmPrompt.lastKnownExact())
        assertEquals("Maya", CompanionNameMirror.read(app))
    }

    private fun upgrade(
        tag: String,
        exactLastKnown: Boolean = true,
    ): List<Reminder> {
        val old = installOldBuildData(tag, exactLastKnown)
        // The update: MY_PACKAGE_REPLACED in the new process, then the first reboot (BOOT_COMPLETED, another process).
        val t0 = System.currentTimeMillis()
        broadcast(RescheduleBroadcast.ACTION_MY_PACKAGE_REPLACED)
        assertArmed(old, t0, System.currentTimeMillis())
        assertDataKept(old)

        ActionsGraph.resetForTests() // a reboot: new process, AlarmManager forgot everything
        forgetAlarmsAsOnReboot()
        if (Build.VERSION.SDK_INT >= 31) ShadowAlarmManager.setCanScheduleExactAlarms(exactLastKnown)
        val t1 = System.currentTimeMillis()
        broadcast(RescheduleBroadcast.ACTION_BOOT_COMPLETED)
        assertArmed(old, t1, System.currentTimeMillis())
        assertDataKept(old)

        // Idempotent: the same broadcast again in this process, then in a new one with the alarms still set.
        val file = File(app.filesDir, JsonFileReminderStore.FILE_NAME).readText()
        broadcast(RescheduleBroadcast.ACTION_BOOT_COMPLETED)
        ActionsGraph.resetForTests()
        val t2 = System.currentTimeMillis()
        broadcast(RescheduleBroadcast.ACTION_MY_PACKAGE_REPLACED)
        assertArmed(old, t1, System.currentTimeMillis().coerceAtLeast(t2))
        assertDataKept(old)
        assertEquals("a second pass writes nothing new", file, File(app.filesDir, JsonFileReminderStore.FILE_NAME).readText())
        return old
    }

    // ---- tests ----

    @Test fun upgradeFrom2e5fd46ReArmsEveryReminderAndKeepsAllData() {
        val old = upgrade("v0.0.1-2e5fd46")
        assertEquals(11, old.size)
        assertTrue("2e5fd46 never wrote an interval", old.all { it.repeat.interval == 1 })
    }

    @Test fun upgradeFromBe0577fReArmsEveryReminderAndKeepsAllData() {
        val old = upgrade("v0.0.1-be0577f")
        assertEquals(13, old.size)
        assertEquals(2, old.single { it.id == "daily-every-2" }.repeat.interval)
        assertEquals(3, old.single { it.id == "weekly-every-3" }.repeat.interval)
    }

    @Test fun fixturesReadAsTheOldBuildsWroteThem() {
        val old = installOldBuildData("v0.0.1-be0577f").associateBy { it.id }
        assertEquals(base + 30 * 60_000L, old.getValue("snoozed-daily").nextFireMillis)
        assertTrue(old.getValue("missed-once").missed)
        assertTrue(old.getValue("monthly-count").aiWritten)
        assertEquals(6, old.getValue("monthly-count").repeat.count)
        assertNotNull(old.getValue("weekly-until").repeat.until)
        assertNull(old.getValue("legacy-daily-nozone").zoneId)
        assertEquals("one line, as JSONObject.toString() wrote it", 1, File(app.filesDir, JsonFileReminderStore.FILE_NAME).readLines().size)
    }

    @Test fun upgradeWithExactAlarmAccessRevokedStillArmsEveryReminder() {
        if (Build.VERSION.SDK_INT < 31) return // no special access before Android 12
        val old = installOldBuildData("v0.0.1-be0577f", exactLastKnown = true)
        ShadowAlarmManager.setCanScheduleExactAlarms(false) // revoked; Android dropped the exact alarms
        val t0 = System.currentTimeMillis()
        broadcast(RescheduleBroadcast.ACTION_MY_PACKAGE_REPLACED)
        assertArmed(old, t0, System.currentTimeMillis())
        assertEquals("inexact primaries only, no safety nets", old.size, shadowOf(am).scheduledAlarms.size)
        assertDataKept(old)
    }

    /** Scheduled alarms left by an earlier fixture in the same case (reset() doesn't drop them). */
    private fun dropScheduledAlarms() {
        shadowOf(am).scheduledAlarms.mapNotNull { it.operation }.forEach { am.cancel(it) }
    }

    /**
     * Regression for the reboot step on a host whose zone isn't Regina. The reboot goes through
     * [forgetAlarmsAsOnReboot], the same path as the upgrade tests, with [hostZone] standing in for the host zone, so
     * removing that helper's restore line fails this on every host (Regina too). The fixtures stay relative to the real
     * clock, as in the upgrade tests, so future and past-due reminders keep their state on any date.
     */
    private fun rebootOnHost(
        tag: String,
        hostZone: String,
    ) {
        ActionsGraph.resetForTests()
        forgetAlarmsAsOnReboot()
        dropScheduledAlarms()
        File(app.filesDir, JsonFileReminderStore.FILE_NAME).delete()
        File(app.filesDir, JsonFileNoteStore.FILE_NAME).delete()
        val old = installOldBuildData(tag)
        val t0 = System.currentTimeMillis()
        broadcast(RescheduleBroadcast.ACTION_MY_PACKAGE_REPLACED)
        assertArmed(old, t0, System.currentTimeMillis())
        assertDataKept(old)

        ActionsGraph.resetForTests() // reboot
        forgetAlarmsAsOnReboot(hostZone)
        assertEquals("the phone's zone survives the reboot", zone.id, TimeZone.getDefault().id)
        if (Build.VERSION.SDK_INT >= 31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val t1 = System.currentTimeMillis()
        broadcast(RescheduleBroadcast.ACTION_BOOT_COMPLETED)
        assertArmed(old, t1, System.currentTimeMillis())
        assertDataKept(old)
        assertTrue(
            "no repeating reminder moved to the host zone",
            stored().values.none { it.repeat.isRepeating && it.zoneId != zone.id },
        )
    }

    @Test fun rebootAfterUpgradeKeepsReminderTimesWhenTheHostZoneIsUtc() {
        rebootOnHost("v0.0.1-be0577f", "UTC")
        rebootOnHost("v0.0.1-2e5fd46", "UTC")
    }

    @Test fun rebootAfterUpgradeKeepsReminderTimesOnOtherHostZones() {
        for (host in listOf("Asia/Tokyo", "America/New_York", "Pacific/Auckland", "America/Regina")) {
            rebootOnHost("v0.0.1-be0577f", host)
            rebootOnHost("v0.0.1-2e5fd46", host)
        }
    }
}
