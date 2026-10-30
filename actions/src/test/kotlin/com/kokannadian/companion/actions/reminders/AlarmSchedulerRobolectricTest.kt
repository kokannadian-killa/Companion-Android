package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.ActionsStartup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm
import org.robolectric.shadows.ShadowLooper

/**
 * The real AlarmReminderScheduler + receivers against Robolectric's AlarmManager (QA review of #21: "JVM fakes can't
 * prove the Android side"). Covers the safety-net alarm, revoked exact access, boot / time / zone / permission-state
 * broadcasts and the idempotent start-up re-arm.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class AlarmSchedulerRobolectricTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val am: AlarmManager = app.getSystemService(AlarmManager::class.java)
    private val shadowAm get() = shadowOf(am)

    private val future get() = System.currentTimeMillis() + 10 * 60_000L

    private fun reminder(
        id: String,
        at: Long = future,
        repeat: Repeat = Repeat.NONE,
    ) = Reminder(id, "text $id", at, repeat, System.currentTimeMillis())

    private fun alarms(): List<ScheduledAlarm> = shadowAm.scheduledAlarms

    private fun ScheduledAlarm.data(): String = shadowOf(operation).savedIntent.data.toString()

    private fun clearAlarms() = alarms().forEach { am.cancel(it.operation!!) }

    private fun ScheduledAlarm.isExact() = windowLengthMs == ShadowAlarmManager.WINDOW_EXACT

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000) // the manifest provider's process-start run, on an empty store
        ActionsGraph.resetForTests() // fresh graph per test (each test has a fresh Application)
        ShadowAlarmManager.reset()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun tearDown() = ActionsGraph.resetForTests()

    @Test fun exactPrimaryAlsoArmsAnInexactSafetyNet() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val exact = AlarmReminderScheduler(app).schedule(reminder("a"))
        assertTrue(exact)
        val byData = alarms().associateBy { it.data() }
        assertEquals(setOf("companion-reminder://a", "companion-reminder-backup://a"), byData.keys)
        val primary = byData.getValue("companion-reminder://a")
        val backup = byData.getValue("companion-reminder-backup://a")
        assertTrue(primary.isExact())
        assertFalse("safety net is inexact", backup.isExact())
        assertTrue(primary.isAllowWhileIdle && backup.isAllowWhileIdle)
        assertEquals(primary.triggerAtMs, backup.triggerAtMs)
        assertNotEquals(shadowOf(primary.operation).requestCode, shadowOf(backup.operation).requestCode)
        assertTrue(shadowOf(primary.operation).isImmutable && shadowOf(backup.operation).isImmutable)
        assertTrue((shadowOf(backup.operation).flags and PendingIntent.FLAG_IMMUTABLE) != 0)
    }

    @Test fun withoutExactAccessOneInexactAlarm() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertFalse(AlarmReminderScheduler(app).schedule(reminder("a")))
        assertEquals(1, alarms().size)
        assertFalse(alarms().single().isExact())
        assertEquals("companion-reminder://a", alarms().single().data())
    }

    @Test fun reschedulingNeverDuplicatesAndCancelRemovesBoth() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val s = AlarmReminderScheduler(app)
        repeat(3) { s.schedule(reminder("a")) }
        s.schedule(reminder("b"))
        assertEquals(4, alarms().size)
        s.cancel("a")
        assertEquals(setOf("companion-reminder://b", "companion-reminder-backup://b"), alarms().map { it.data() }.toSet())
    }

    @Test fun losingExactAccessDropsTheBackupWhenRearmedInexact() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val s = AlarmReminderScheduler(app)
        s.schedule(reminder("a"))
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        s.schedule(reminder("a"))
        assertEquals(listOf("companion-reminder://a"), alarms().map { it.data() })
    }

    @Test fun revokedExactAccessStillDeliversThroughTheSafetyNetOnce() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(reminder("a", at = System.currentTimeMillis() - 1_000))
        // Revoke: Android deletes every exact alarm and sends no broadcast.
        alarms().filter { it.isExact() }.forEach { am.cancel(it.operation!!) }
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val backup = alarms().single()
        assertEquals("companion-reminder-backup://a", backup.data())
        shadowAm.fireAlarm(backup)
        ShadowLooper.idleMainLooper()
        assertEquals(1, shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size)
        assertEquals(null, g.reminderEngine.store.get("a"))
        assertTrue(alarms().isEmpty())
    }

    @Test fun bothAlarmsDeliveringShowsOneNotification() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(reminder("a", at = System.currentTimeMillis() - 1_000))
        val receiver = ReminderReceiver()
        receiver.onReceive(app, AlarmReminderScheduler.fireIntent(app, "a", backup = false))
        assertTrue("primary handled -> backup cancelled", alarms().isEmpty())
        receiver.onReceive(app, AlarmReminderScheduler.fireIntent(app, "a", backup = true)) // already in flight
        assertEquals(1, shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size)
    }

    @Test fun notifyFailureKeepsTheReminder() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(reminder("a", at = System.currentTimeMillis() - 1_000))
        ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, "a", backup = false))
        assertTrue(
            g.reminderEngine.store
                .get("a")!!
                .missed,
        )
        assertTrue(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.isEmpty())
    }

    @Test fun bootReArmsStoredRemindersOncePerProcess() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val g = ActionsGraph.get(app)
        g.reminderEngine.store.upsert(reminder("a"))
        g.reminderEngine.store.upsert(reminder("past", at = System.currentTimeMillis() - 60_000))
        RescheduleReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(4, alarms().size)
        val past = alarms().first { it.data() == "companion-reminder://past" }
        assertTrue("past due fires once, soon", past.triggerAtMs - System.currentTimeMillis() in 0..ReminderEngine.OVERDUE_DELAY_MS)
        clearAlarms()
        RescheduleReceiver().onReceive(app, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertTrue("already done for this process", alarms().isEmpty())
    }

    @Test fun startUpRescheduleIsIdempotent() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val g = ActionsGraph.get(app)
        g.reminderEngine.store.upsert(reminder("a"))
        g.reminderEngine.store.upsert(reminder("b", repeat = Repeat.DAILY))
        g.reminderEngine.rescheduleAll()
        val first = alarms().map { it.data() to it.triggerAtMs }.toSet()
        g.reminderEngine.rescheduleAll()
        g.ensureStarted()
        assertEquals(4, alarms().size)
        assertEquals(first, alarms().map { it.data() to it.triggerAtMs }.toSet())
    }

    @Test fun timeAndZoneChangesReArm() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val g = ActionsGraph.get(app)
        g.reminderEngine.store.upsert(reminder("a"))
        RescheduleReceiver().onReceive(app, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        assertEquals(2, alarms().size)
        clearAlarms()
        RescheduleReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED)) // "android.intent.action.TIME_SET"
        assertEquals(2, alarms().size)
    }

    @Test fun exactAccessGrantReArmsExact() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(reminder("a"))
        assertFalse(alarms().single().isExact())
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        RescheduleReceiver().onReceive(app, Intent(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED))
        assertEquals(2, alarms().size)
        assertTrue(alarms().any { it.isExact() && it.data() == "companion-reminder://a" })
    }

    @Test fun manifestRegistersTheTimeReceiversAndStartupProvider() {
        for (action in listOf(Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_BOOT_COMPLETED)) {
            val hits = app.packageManager.queryBroadcastReceivers(Intent(action).setPackage(app.packageName), 0)
            assertTrue(action, hits.any { it.activityInfo.name.endsWith("RescheduleReceiver") && !it.activityInfo.exported })
        }
        assertTrue(app.packageManager.resolveContentProvider("${app.packageName}.actions-startup", 0) != null)
    }
}

/** Below API 31 exact alarms need no access: always exact + safety net. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class AlarmSchedulerApi30RobolectricTest {
    @Test fun exactWithoutAnyPermissionBelowS() {
        val app: Application = ApplicationProvider.getApplicationContext()
        ShadowAlarmManager.reset()
        assertTrue(AlarmReminderScheduler(app).schedule(Reminder("a", "t", System.currentTimeMillis() + 60_000, Repeat.NONE, 0L)))
        assertEquals(2, shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }
}
