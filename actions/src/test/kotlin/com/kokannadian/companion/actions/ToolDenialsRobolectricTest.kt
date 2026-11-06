package com.kokannadian.companion.actions

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.platform.AndroidAppCatalog
import com.kokannadian.companion.actions.platform.AndroidDevicePermissions
import com.kokannadian.companion.actions.platform.AndroidIntentLauncher
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.reminders.AlarmReminderScheduler
import com.kokannadian.companion.actions.reminders.AndroidReminderNotifier
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.tools.AddCalendarEventTool
import com.kokannadian.companion.actions.tools.OpenAppTool
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.actions.tools.StartTimerTool
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.GetApp
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Clock

/**
 * The tool-denial matrix (docs/TOOL-DENIALS.md) against the real Android pieces (AndroidDevicePermissions,
 * AndroidIntentLauncher, AndroidAppCatalog, AlarmReminderScheduler, JSON stores) on API 26, 33, 34 and 35.
 * POST_NOTIFICATIONS cases apply on 33+, exact-alarm cases on 31+ (here 33/34/35); everything else on every level.
 * Every case: ok=false with a plain message (needsPermission only when a grant fixes it), no crash, and the reminder
 * store always matches the armed alarms.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 33, 34, 35])
class ToolDenialsRobolectricTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val am: AlarmManager = app.getSystemService(AlarmManager::class.java)
    private val nm: NotificationManager = app.getSystemService(NotificationManager::class.java)
    private val sdk = Build.VERSION.SDK_INT
    private val remind = """{"text":"call mom","in_minutes":10}"""

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        ShadowAlarmManager.reset()
        if (sdk >= Build.VERSION_CODES.S) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        if (sdk >= Build.VERSION_CODES.TIRAMISU) shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app).checkActivities(true) // startActivity throws ActivityNotFoundException when nothing resolves
    }

    @After fun tearDown() = ActionsGraph.resetForTests()

    private fun graph() = ActionsGraph.get(app)

    private fun tool(name: String): CompanionTool = graph().tools.first { it.name == name }

    private fun run(
        name: String,
        args: String,
    ): ToolResult = runBlocking { tool(name).invoke(args, CallOrigin.MODEL) }

    private fun ToolResult.error(): String? = data?.let { JSONObject(it).optString("error", null) }

    private fun storedIds() =
        graph()
            .reminderEngine.store
            .all()
            .map { it.id }
            .toSet()

    private fun primaryAlarmIds() =
        shadowOf(am)
            .scheduledAlarms
            .map { shadowOf(it.operation).savedIntent }
            .filterNot { it.getBooleanExtra(AlarmReminderScheduler.EXTRA_BACKUP, false) }
            .map { it.getStringExtra(AlarmReminderScheduler.EXTRA_ID) }
            .toSet()

    /** Never half-done: every saved reminder has its alarm and every alarm has its reminder. */
    private fun assertConsistent() = assertEquals("API $sdk: store == alarms", storedIds(), primaryAlarmIds())

    private fun assertFriendlyFailure(r: ToolResult) {
        assertFalse("API $sdk: ${r.message}", r.ok)
        assertTrue("API $sdk plain message: ${r.message}", r.message.isNotBlank() && "Exception" !in r.message)
    }

    private fun revokeNotifications() = shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun blockReminderChannel() {
        // Created before the graph, so ensureChannel() keeps it: the state after the user blocks the category.
        nm.createNotificationChannel(
            NotificationChannel(AndroidReminderNotifier.CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_NONE),
        )
    }

    private fun installLauncherApp(pkg: String) {
        val c = ComponentName(pkg, "$pkg.MainActivity")
        shadowOf(app.packageManager).addActivityIfNotPresent(c)
        shadowOf(app.packageManager).addIntentFilterForActivity(
            c,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    /** A context whose startActivity throws, like a platform SecurityException / ActivityNotFoundException. */
    private class ThrowingContext(
        base: Context,
        private val error: RuntimeException,
    ) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun startActivity(intent: Intent?) = throw error
    }

    // ---- set_reminder: POST_NOTIFICATIONS (33+) ---------------------------------------------------------------------

    @Test fun notificationPermissionDeniedUpFront() {
        revokeNotifications()
        val r = run(ToolNames.SET_REMINDER, remind)
        if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            assertFriendlyFailure(r)
            assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
            assertTrue(storedIds().isEmpty())
        } else {
            assertTrue("API $sdk has no runtime notification permission: ${r.message}", r.ok)
        }
        assertConsistent()
    }

    @Test fun permissionRevokedBetweenApprovalAndInvoke() =
        runBlocking {
            assumeTrue(sdk >= Build.VERSION_CODES.TIRAMISU)
            val registry = ToolRegistry(graph().tools)
            val card = registry.dispatch(ToolNames.SET_REMINDER, remind).approvalRequest
            assertNotNull("set_reminder asks first", card)
            val approval = registry.approve(card!!.id)!!
            revokeNotifications() // user flips it off in Settings while the card is up
            val r = registry.dispatch(ToolNames.SET_REMINDER, remind, approval)
            assertFriendlyFailure(r)
            assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
            assertTrue(storedIds().isEmpty())
            assertConsistent()
            // The same card is re-armed: granting it and approving that card again sets it.
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            val again = registry.approve(card.id)
            assertNotNull("card re-armed after needsPermission", again)
            val retry = registry.dispatch(ToolNames.SET_REMINDER, remind, again)
            assertTrue(retry.message, retry.ok)
            assertEquals(1, storedIds().size)
            assertConsistent()
        }

    @Test fun permissionRevokedMidSessionAndPermanentlyDenied() {
        assumeTrue(sdk >= Build.VERSION_CODES.TIRAMISU)
        assertTrue(run(ToolNames.SET_REMINDER, remind).ok)
        revokeNotifications()
        // "Don't ask again": the tool can't tell, and needn't; the app's requester sends the user to Settings instead.
        repeat(2) {
            val r = run(ToolNames.SET_REMINDER, """{"text":"stretch","in_minutes":5}""")
            assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
        }
        assertEquals("the earlier reminder is kept", 1, storedIds().size)
        assertConsistent()
        // When it fires with the permission gone, it's kept as missed instead of being dropped unseen.
        val notifier = AndroidReminderNotifier(app, AndroidDevicePermissions(app))
        assertFalse(
            notifier.show(
                graph()
                    .reminderEngine.store
                    .all()
                    .single(),
            ),
        )
    }

    // ---- set_reminder: notifications off / channel blocked (all levels) ---------------------------------------------

    @Test fun notificationsTurnedOffInSettings() {
        shadowOf(nm).setNotificationsEnabled(false)
        val r = run(ToolNames.SET_REMINDER, remind)
        assertFriendlyFailure(r)
        assertEquals(
            "no runtime grant fixes this: the card opens the app's notification settings",
            AndroidPermissionNames.APP_NOTIFICATION_SETTINGS,
            r.needsPermission,
        )
        assertEquals("notifications_disabled", r.error())
        assertTrue(storedIds().isEmpty())
        assertConsistent()
    }

    @Test fun remindersChannelBlocked() {
        blockReminderChannel()
        val r = run(ToolNames.SET_REMINDER, remind)
        assertFriendlyFailure(r)
        assertEquals(AndroidPermissionNames.CHANNEL_NOTIFICATION_SETTINGS, r.needsPermission)
        assertEquals("reminders_channel_disabled", r.error())
        assertTrue(r.message, r.message.startsWith("Reminder notifications are switched off"))
        assertTrue(storedIds().isEmpty())
        assertConsistent()
        val notifier = AndroidReminderNotifier(app, AndroidDevicePermissions(app))
        assertFalse("a blocked channel would swallow it", notifier.show(Reminder("x", "t", 0, Repeat.NONE, 0)))
    }

    // ---- set_reminder: exact alarms (31+; default-deny on 34/35) ----------------------------------------------------

    @Test fun exactAlarmsOff() {
        if (sdk >= Build.VERSION_CODES.S) ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val first = run(ToolNames.SET_REMINDER, remind)
        if (sdk >= Build.VERSION_CODES.S) {
            assertFriendlyFailure(first)
            assertEquals(AndroidPermissionNames.SCHEDULE_EXACT_ALARM, first.needsPermission)
            assertTrue(storedIds().isEmpty())
            val second = run(ToolNames.SET_REMINDER, remind)
            assertTrue(second.message, second.ok)
            assertTrue(second.message, second.message.contains("may be up to about an hour late, or later while the phone is asleep"))
            assertTrue(shadowOf(am).scheduledAlarms.none { it.windowLengthMs == ShadowAlarmManager.WINDOW_EXACT })
        } else {
            assertTrue("API $sdk: exact is always allowed", first.ok)
        }
        assertConsistent()
    }

    // ---- list / cancel reminders, notes: no permission needed -------------------------------------------------------

    @Test fun listCancelAndNotesWorkWithEverythingDenied() {
        assertTrue(run(ToolNames.SET_REMINDER, remind).ok)
        revokeNotifications()
        shadowOf(nm).setNotificationsEnabled(false)
        if (sdk >= Build.VERSION_CODES.S) ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertTrue(run(ToolNames.LIST_REMINDERS, "{}").ok)
        val id = storedIds().single()
        assertTrue(run(ToolNames.CANCEL_REMINDER, """{"id":"$id"}""").ok)
        assertTrue(storedIds().isEmpty())
        assertTrue("both alarms gone", shadowOf(am).scheduledAlarms.isEmpty())
        val cancelAgain = run(ToolNames.CANCEL_REMINDER, """{"id":"$id"}""")
        assertFriendlyFailure(cancelAgain)
        assertEquals("not_found", cancelAgain.error())

        assertTrue(run(ToolNames.CREATE_NOTE, """{"body":"milk"}""").ok)
        assertTrue(run(ToolNames.LIST_NOTES, "{}").ok)
        val noteId =
            JSONObject(run(ToolNames.LIST_NOTES, "{}").data!!)
                .getJSONArray("notes")
                .getJSONObject(0)
                .getString("id")
        assertTrue(run(ToolNames.DELETE_NOTE, """{"id":"$noteId"}""").ok)
        // #218: a note that's already gone is a plain answer (ok=true, "answered", nothing deleted), not a failure.
        val deleteAgain = run(ToolNames.DELETE_NOTE, """{"id":"$noteId"}""")
        assertTrue("API $sdk: ${deleteAgain.message}", deleteAgain.ok)
        assertEquals("I couldn't find that note. It may already be deleted.", deleteAgain.message)
        val again = JSONObject(deleteAgain.data!!)
        assertTrue("API $sdk answered", again.getBoolean("answered"))
        assertFalse("API $sdk deleted", again.getBoolean("deleted"))
    }

    // ---- alarms, timers, calendar: no handler / platform throws -----------------------------------------------------

    private val intentCalls =
        listOf(
            ToolNames.SET_ALARM to """{"hour":7,"minute":30}""",
            ToolNames.START_TIMER to """{"seconds":300}""",
            ToolNames.ADD_CALENDAR_EVENT to """{"title":"Dentist","start":"2026-10-30T09:00"}""",
        )

    @Test fun noClockOrCalendarAppOffersGetApp() {
        for ((name, args) in intentCalls) {
            val r = run(name, args)
            assertFriendlyFailure(r)
            assertEquals(name, "unavailable", r.error())
            assertNull(name, r.needsPermission)
            assertTrue(name, JSONObject(r.data!!).has(GetApp.OFFER_KEY))
        }
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun calendarNeedsNoCalendarPermission() {
        val c = ComponentName("com.android.calendar", "com.android.calendar.EditEventActivity")
        shadowOf(app.packageManager).addActivityIfNotPresent(c)
        shadowOf(app.packageManager).addIntentFilterForActivity(
            c,
            IntentFilter(Intent.ACTION_INSERT).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("content")
            },
        )
        shadowOf(app).denyPermissions(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        val r = run(ToolNames.ADD_CALENDAR_EVENT, """{"title":"Dentist","start":"2026-10-30T09:00"}""")
        assertTrue(r.message, r.ok)
        assertNull(r.needsPermission)
        assertEquals(Intent.ACTION_INSERT, shadowOf(app).nextStartedActivity.action)
    }

    @Test fun securityExceptionFromThePlatform() {
        val launcher = AndroidIntentLauncher(ThrowingContext(app, SecurityException("not allowed")))
        val tools =
            listOf(SetAlarmTool(launcher), StartTimerTool(launcher), AddCalendarEventTool(launcher, Clock.systemDefaultZone()))
        val messages =
            mapOf(
                ToolNames.SET_ALARM to "The clock app didn't accept that alarm, so no alarm was set. You can set it in the Clock app.",
                ToolNames.START_TIMER to
                    "The clock app didn't accept that timer, so no timer is running. You can start it in the Clock app.",
                ToolNames.ADD_CALENDAR_EVENT to
                    "The calendar app didn't open, so nothing was added. You can add the event in your calendar app.",
            )
        for ((name, args) in intentCalls) {
            val r = runBlocking { tools.first { it.name == name }.invoke(args, CallOrigin.MODEL) }
            assertFriendlyFailure(r)
            assertEquals(messages.getValue(name), r.message)
            assertNull(r.needsPermission)
        }
    }

    @Test fun activityNotFoundThrownByThePlatform() {
        val launcher = AndroidIntentLauncher(ThrowingContext(app, ActivityNotFoundException("gone")))
        val r = runBlocking { SetAlarmTool(launcher).invoke("""{"hour":7,"minute":30}""", CallOrigin.MODEL) }
        assertFriendlyFailure(r)
        assertEquals("unavailable", r.error())
    }

    // ---- open_app / get_app ----------------------------------------------------------------------------------------

    @Test fun openAppMissingAndThrowing() {
        val missing = run(ToolNames.OPEN_APP, """{"app_name":"Spotify"}""")
        assertFriendlyFailure(missing)
        assertEquals("Spotify isn't installed.", missing.message)

        installLauncherApp("com.spotify.music")
        val ctx = ThrowingContext(app, SecurityException("blocked"))
        val tool = OpenAppTool(AndroidAppCatalog(ctx), AndroidIntentLauncher(ctx), Dispatchers.Unconfined)
        val failed = runBlocking { tool.invoke("""{"app_name":"Spotify"}""", CallOrigin.MODEL) }
        assertFriendlyFailure(failed)

        val gone = ThrowingContext(app, ActivityNotFoundException("uninstalled mid-launch"))
        val noHandler =
            runBlocking {
                OpenAppTool(
                    AndroidAppCatalog(gone),
                    AndroidIntentLauncher(gone),
                    Dispatchers.Unconfined,
                ).invoke("""{"app_name":"Spotify"}""", CallOrigin.MODEL)
            }
        assertFriendlyFailure(noHandler)
    }

    @Test fun getAppWithNoStoreOrBrowser() {
        val r = run(ToolNames.GET_APP, """{"app_name":"Spotify"}""")
        assertFriendlyFailure(r)
        assertEquals("unavailable", r.error())
        assertNull(shadowOf(app).nextStartedActivity)
    }
}
