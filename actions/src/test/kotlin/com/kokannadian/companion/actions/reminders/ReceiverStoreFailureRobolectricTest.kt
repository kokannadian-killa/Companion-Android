package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.ActionsStartup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm
import java.io.File
import java.time.Instant
import java.time.ZoneId

/**
 * The reminder receivers run with the app closed, where any throw kills the process. A store write that fails (full
 * disk: the file write throws an IOException) must not crash them, on the real store, scheduler and notifier.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class ReceiverStoreFailureRobolectricTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val am: AlarmManager = app.getSystemService(AlarmManager::class.java)
    private val nm: NotificationManager = app.getSystemService(NotificationManager::class.java)
    private val zone get() = ZoneId.systemDefault()

    /** A directory where the store's temp file goes: every save then fails with an IOException, like a full disk. */
    private val tmp get() = File(app.filesDir, JsonFileReminderStore.FILE_NAME + ".tmp")

    private fun breakWrites() = check(tmp.mkdirs())

    private fun alarms(): List<ScheduledAlarm> = shadowOf(am).scheduledAlarms

    private fun primaryAt(id: String): Long? =
        alarms().singleOrNull { shadowOf(it.operation).savedIntent.data.toString() == "companion-reminder://$id" }?.triggerAtMs

    private fun daily(
        id: String,
        at: Long,
        zoneId: String = zone.id,
    ) = Reminder(id, "pills", at, Repeat.DAILY, at, zoneId, anchor = Instant.ofEpochMilli(at).atZone(ZoneId.of(zoneId)).toLocalDateTime())

    private fun fire(id: String) = ReminderReceiver().onReceive(app, AlarmReminderScheduler.fireIntent(app, id, backup = false))

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        ShadowAlarmManager.reset()
        if (Build.VERSION.SDK_INT >= 31) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun tearDown() {
        tmp.deleteRecursively()
        ActionsGraph.resetForTests()
    }

    @Test fun firedDailyWithAFailingSaveStillNotifiesAndArmsTheNextOne() {
        val g = ActionsGraph.get(app)
        val at = System.currentTimeMillis() - 1_000
        g.reminderEngine.add(daily("d", at))
        breakWrites()

        fire("d") // threw IOException out of onReceive before

        assertEquals(1, shadowOf(nm).allNotifications.size)
        val next =
            Instant
                .ofEpochMilli(at)
                .atZone(zone)
                .plusDays(1)
                .toInstant()
                .toEpochMilli()
        assertEquals("the series goes on", next, primaryAt("d"))
        assertEquals(
            "the save failed, so the store still holds the shown one",
            at,
            g.reminderEngine.store
                .get("d")!!
                .triggerAtMillis,
        )
    }

    @Test fun firedOneTimeWithAFailingRemoveIsKeptAndReArmedOnTheNextReschedule() {
        val g = ActionsGraph.get(app)
        g.reminderEngine.add(Reminder("o", "call mom", System.currentTimeMillis() - 1_000, Repeat.NONE, 0L, zone.id))
        breakWrites()

        fire("o")

        assertEquals(1, shadowOf(nm).allNotifications.size)
        assertNotNull("not lost: the remove failed", g.reminderEngine.store.get("o"))
        tmp.deleteRecursively()
        ShadowAlarmManager.reset()
        RescheduleReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        assertNotNull("re-armed once more (shown again as overdue)", primaryAt("o"))
    }

    @Test fun rescheduleWithAFailingSaveDoesNotThrowAndArmsTheRest() {
        val g = ActionsGraph.get(app)
        val now = System.currentTimeMillis()
        val other = if (zone.id == "Pacific/Kiritimati") "Pacific/Pago_Pago" else "Pacific/Kiritimati"
        // Set in another zone: rescheduleAll moves it to this zone's local time and saves it (that save fails).
        g.reminderEngine.add(daily("moved", now + 3_600_000L, zoneId = other))
        val later = now + 48 * 3_600_000L
        g.reminderEngine.add(Reminder("later", "dentist", later, Repeat.NONE, now, zone.id))
        breakWrites()
        ShadowAlarmManager.reset() // a reboot / force stop cleared them

        RescheduleReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED)) // the IOException stopped the loop and threw before

        assertEquals(later, primaryAt("later"))
    }
}
