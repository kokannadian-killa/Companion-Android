package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.ActionsStartup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm
import java.time.Instant
import java.time.ZoneId

/**
 * Recurring reminders on the real AlarmReminderScheduler, notifier and receivers: fire → next occurrence armed, a missed
 * one shown once, and the Snooze / Done notification buttons. minSdk 26 and the current targets.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class RecurringAlarmRobolectricTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val am: AlarmManager = app.getSystemService(AlarmManager::class.java)
    private val nm: NotificationManager = app.getSystemService(NotificationManager::class.java)

    private fun alarms(): List<ScheduledAlarm> = shadowOf(am).scheduledAlarms

    private fun ScheduledAlarm.data(): String = shadowOf(operation).savedIntent.data.toString()

    private fun primary(id: String) = alarms().single { it.data() == "companion-reminder://$id" }

    private fun notifications(): List<Notification> = shadowOf(nm).allNotifications

    private val zone get() = ZoneId.systemDefault()

    private fun daily(
        id: String,
        at: Long,
    ): Reminder {
        val anchor = Instant.ofEpochMilli(at).atZone(zone).toLocalDateTime()
        return Reminder(id, "pills", at, Repeat.DAILY, at, zone.id, anchor = anchor)
    }

    /** The same local time [days] days after [at], in the device zone (DST-safe). */
    private fun plusDays(
        at: Long,
        days: Long,
    ) = Instant
        .ofEpochMilli(at)
        .atZone(zone)
        .plusDays(days)
        .toInstant()
        .toEpochMilli()

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        ShadowAlarmManager.reset()
        if (Build.VERSION.SDK_INT >= 31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun tearDown() = ActionsGraph.resetForTests()

    @Test fun firingARepeatingReminderShowsItAndArmsOnlyTheNextOccurrence() {
        val g = ActionsGraph.get(app)
        val at = System.currentTimeMillis() - 1_000
        g.reminderEngine.add(daily("d", at))
        ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, "d", backup = false))
        assertEquals(1, notifications().size)
        assertEquals("Reminder", notifications().single().extras.getString(Notification.EXTRA_TITLE))
        val next = g.reminderEngine.store.get("d")!!
        assertEquals(plusDays(at, 1), next.triggerAtMillis)
        assertEquals("primary + safety net for the next one only", 2, alarms().size)
        assertEquals(next.triggerAtMillis, primary("d").triggerAtMs)
        // The safety net for the occurrence just shown finds it advanced: re-arms, no second notification.
        ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, "d", backup = true))
        assertEquals(1, notifications().size)
    }

    @Test fun missedOccurrencesAfterABootShowOnceAsMissed() {
        val g = ActionsGraph.get(app)
        val threeDaysAgo = plusDays(System.currentTimeMillis() - 60_000, -3)
        g.reminderEngine.store.upsert(daily("d", threeDaysAgo))
        RescheduleReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(primary("d").triggerAtMs - System.currentTimeMillis() in 0..ReminderEngine.OVERDUE_DELAY_MS)
        ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, "d", backup = false))
        assertEquals(1, notifications().size)
        assertEquals("Missed reminder", notifications().single().extras.getString(Notification.EXTRA_TITLE))
        val next = g.reminderEngine.store.get("d")!!
        assertEquals(plusDays(threeDaysAgo, 4), next.triggerAtMillis)
        assertEquals(5, next.occurrence)
        assertEquals(next.triggerAtMillis, primary("d").triggerAtMs)
    }

    @Test fun notificationHasImmutableSnoozeAndDoneButtons() {
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(Reminder("a", "call mom", System.currentTimeMillis() - 1_000, createdAtMillis = 0))
        ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, "a", backup = false))
        val n = notifications().single()
        assertEquals(listOf("Snooze 10 min", "Done"), n.actions.map { it.title.toString() })
        for (a in n.actions) {
            val pi = shadowOf(a.actionIntent)
            assertTrue(pi.isImmutable)
            assertTrue(pi.isBroadcastIntent)
            assertEquals(ReminderActionReceiver::class.java.name, pi.savedIntent.component!!.className)
        }
        assertNull("one-time: removed once shown", g.reminderEngine.store.get("a"))
    }

    @Test fun snoozeTapReArmsTheSameIdTenMinutesOutAndDismisses() {
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(Reminder("a", "call mom", System.currentTimeMillis() - 1_000, createdAtMillis = 0))
        ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, "a", backup = false))
        val snooze = notifications().single().actions[0]
        val before = System.currentTimeMillis()
        ReminderActionReceiver().onReceive(app, shadowOf(snooze.actionIntent).savedIntent)
        assertTrue("notification dismissed", notifications().isEmpty())
        val r = g.reminderEngine.store.get("a")!!
        assertEquals("call mom", r.text)
        assertTrue(r.triggerAtMillis - before in 10 * 60_000L - 1_000..10 * 60_000L + 5_000)
        assertEquals(r.triggerAtMillis, primary("a").triggerAtMs)
    }

    @Test fun doneTapDismissesAndKeepsTheSeries() {
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(daily("d", System.currentTimeMillis() - 1_000))
        ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, "d", backup = false))
        val next = g.reminderEngine.store.get("d")!!
        ReminderActionReceiver().onReceive(app, shadowOf(notifications().single().actions[1].actionIntent).savedIntent)
        assertTrue(notifications().isEmpty())
        assertEquals(next, g.reminderEngine.store.get("d"))
        assertEquals(next.triggerAtMillis, primary("d").triggerAtMs)
    }

    @Test fun manifestRegistersTheActionReceiverNotExported() {
        val hits =
            app.packageManager.queryBroadcastReceivers(
                Intent(AndroidReminderNotifier.ACTION_SNOOZE).setClassName(app, ReminderActionReceiver::class.java.name),
                0,
            )
        assertTrue(hits.isNotEmpty())
        assertFalse(hits.single().activityInfo.exported)
    }
}
