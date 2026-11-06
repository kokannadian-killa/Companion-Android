package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.GetApp
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tool-denial matrix (docs/TOOL-DENIALS.md) on fakes: every denial is a friendly ok=false result, never a throw, and
 * the reminder store and its alarms never disagree. [com.kokannadian.companion.actions.ToolDenialsRobolectricTest] runs
 * the same cases against the real Android pieces on API 26/33/34/35.
 */
class ToolDenialsTest {
    private val g = TestGraph()

    private fun tool(name: String) = g.graph.tools.first { it.name == name }

    private fun run(
        name: String,
        args: String,
    ): ToolResult = runBlocking { tool(name).invoke(args, CallOrigin.MODEL) }

    private fun ToolResult.error(): String? = data?.let { JSONObject(it).optString("error", null) }

    private fun assertConsistent() = assertEquals("store ids == armed alarms", g.store.map.keys, g.scheduler.scheduled.keys)

    private fun assertFriendlyFailure(r: ToolResult) {
        assertFalse(r.message, r.ok)
        assertTrue("plain message: ${r.message}", r.message.isNotBlank() && "Exception" !in r.message)
    }

    private val remind = """{"text":"call mom","in_minutes":10}"""

    // ---- set_reminder -----------------------------------------------------------------------------------------------

    @Test fun notificationPermissionDeniedAsksForItAndSavesNothing() {
        g.permissions.postNotifications = false
        val r = run(ToolNames.SET_REMINDER, remind)
        assertFriendlyFailure(r)
        assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
        assertTrue(g.store.map.isEmpty())
        assertConsistent()
    }

    @Test fun permanentlyDeniedStillReportsTheSamePermissionEveryTime() {
        g.permissions.postNotifications = false
        repeat(3) {
            val r = run(ToolNames.SET_REMINDER, remind)
            assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
        }
        assertTrue(g.store.map.isEmpty())
    }

    @Test fun revokedMidSessionKeepsEarlierRemindersAndAsksAgain() {
        assertTrue(run(ToolNames.SET_REMINDER, remind).ok)
        g.permissions.postNotifications = false
        val r = run(ToolNames.SET_REMINDER, """{"text":"stretch","in_minutes":5}""")
        assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
        assertEquals(1, g.store.map.size)
        assertConsistent()
    }

    @Test fun notificationsOffInSettingsIsNotAGrant() {
        g.permissions.enabled = false
        val r = run(ToolNames.SET_REMINDER, remind)
        assertFriendlyFailure(r)
        assertEquals(
            "no runtime grant fixes this: the card opens the app's notification settings",
            AndroidPermissionNames.APP_NOTIFICATION_SETTINGS,
            r.needsPermission,
        )
        assertEquals("notifications_disabled", r.error())
        assertTrue(r.message, r.message.contains("Settings"))
        assertTrue(g.store.map.isEmpty())
    }

    @Test fun blockedRemindersChannelFailsWithoutSaving() {
        g.permissions.channel = false
        val r = run(ToolNames.SET_REMINDER, remind)
        assertFriendlyFailure(r)
        assertEquals(AndroidPermissionNames.CHANNEL_NOTIFICATION_SETTINGS, r.needsPermission)
        assertEquals("reminders_channel_disabled", r.error())
        assertEquals(PersonaLines.REMINDERS_CHANNEL_OFF, r.message) // the card and the tool say the same thing
        assertTrue(g.store.map.isEmpty())
        assertConsistent()
    }

    @Test fun schedulerThrowingRollsTheReminderBack() {
        g.scheduler.failSchedule = { IllegalStateException("Maximum limit of concurrent alarms 500 reached") }
        val r = run(ToolNames.SET_REMINDER, remind)
        assertFriendlyFailure(r)
        assertEquals("I couldn't schedule that reminder, so I didn't save it. Please try again.", r.message)
        assertTrue("no reminder saved without an alarm", g.store.map.isEmpty())
        assertConsistent()
    }

    @Test fun schedulerSecurityExceptionRollsBackToo() {
        g.scheduler.failSchedule = { SecurityException("exact alarm access revoked") }
        assertFalse(run(ToolNames.SET_REMINDER, remind).ok)
        assertTrue(g.store.map.isEmpty())
        assertConsistent()
    }

    @Test fun exactAlarmsOffAsksOnceThenSetsItInexact() {
        g.permissions.exact = false
        g.scheduler.exact = false
        val first = run(ToolNames.SET_REMINDER, remind)
        assertEquals(AndroidPermissionNames.SCHEDULE_EXACT_ALARM, first.needsPermission)
        assertTrue(g.store.map.isEmpty())
        val second = run(ToolNames.SET_REMINDER, remind)
        assertTrue(second.message, second.ok)
        assertTrue(second.message, second.message.contains("may be up to about an hour late, or later while the phone is asleep"))
        assertConsistent()
    }

    @Test fun exactAlarmsNotAskedBelowApi31() {
        g.permissions.sdkInt = 30
        g.permissions.exact = false // never reported below 31, but the tool mustn't ask even if it were
        val r = run(ToolNames.SET_REMINDER, remind)
        assertTrue(r.message, r.ok)
    }

    // ---- list / cancel reminders ------------------------------------------------------------------------------------

    @Test fun listAndCancelWorkWithNotificationsAndExactAlarmsOff() {
        assertTrue(run(ToolNames.SET_REMINDER, remind).ok)
        g.permissions.postNotifications = false
        g.permissions.enabled = false
        g.permissions.channel = false
        g.permissions.exact = false
        assertTrue(run(ToolNames.LIST_REMINDERS, "{}").ok)
        val id =
            g.store.map.keys
                .single()
        val c = run(ToolNames.CANCEL_REMINDER, """{"id":"$id"}""")
        assertTrue(c.message, c.ok)
        assertTrue(g.store.map.isEmpty())
        assertConsistent()
    }

    @Test fun cancelWhoseStoreWriteFailsLeavesReminderAndAlarm() {
        assertTrue(run(ToolNames.SET_REMINDER, remind).ok)
        val id =
            g.store.map.keys
                .single()
        g.store.failRemove = IllegalStateException("disk full")
        val c = run(ToolNames.CANCEL_REMINDER, """{"id":"$id"}""")
        assertFriendlyFailure(c)
        assertEquals("Something went wrong cancelling that reminder.", c.message)
        assertEquals(setOf(id), g.store.map.keys)
        assertConsistent()
    }

    @Test fun cancelWhoseAlarmCancelFailsStillRemovesAndTheStrayAlarmIsHarmless() {
        assertTrue(run(ToolNames.SET_REMINDER, remind).ok)
        val id =
            g.store.map.keys
                .single()
        g.scheduler.failCancel = SecurityException("boom")
        assertTrue(run(ToolNames.CANCEL_REMINDER, """{"id":"$id"}""").ok)
        assertTrue(g.store.map.isEmpty())
        g.scheduler.failCancel = null
        g.engine.onFired(id) // the leftover alarm goes off: nothing shown, alarm dropped
        assertTrue(g.notifier.shown.isEmpty())
        assertConsistent()
    }

    @Test fun rescheduleAllSkipsAReminderThatCantBeArmed() {
        val a = Reminder("a", "one", TEST_NOW.toEpochMilli() + 60_000, Repeat.NONE, TEST_NOW.toEpochMilli())
        val b = Reminder("b", "two", TEST_NOW.toEpochMilli() + 120_000, Repeat.NONE, TEST_NOW.toEpochMilli())
        g.store.upsert(a)
        g.store.upsert(b)
        g.scheduler.failSchedule = { r -> if (r.id == "a") IllegalStateException("limit") else null }
        assertEquals(2, g.engine.rescheduleAll())
        assertTrue("b is still armed", "b" in g.scheduler.scheduled)
        assertTrue(g.log.any { "couldn't re-arm" in it })
    }

    @Test fun notificationBlockedAtFireTimeKeepsTheReminderAsMissed() {
        assertTrue(run(ToolNames.SET_REMINDER, remind).ok)
        val id =
            g.store.map.keys
                .single()
        g.notifier.result = false // what AndroidReminderNotifier reports for a revoked permission or blocked channel
        g.clock.now = g.clock.now.plusSeconds(11 * 60)
        g.engine.onFired(id)
        assertTrue(
            g.store.map
                .getValue(id)
                .missed,
        )
    }

    // ---- intent tools -----------------------------------------------------------------------------------------------

    private val intentCalls =
        listOf(
            ToolNames.SET_ALARM to """{"hour":7,"minute":30}""",
            ToolNames.START_TIMER to """{"seconds":300}""",
            ToolNames.ADD_CALENDAR_EVENT to """{"title":"Dentist","start":"2026-10-30T09:00"}""",
        )

    @Test fun noHandlerOffersGetAppAndNeverClaimsSuccess() {
        g.launcher.outcome = { LaunchOutcome.NO_HANDLER }
        for ((name, args) in intentCalls) {
            val r = run(name, args)
            assertFriendlyFailure(r)
            assertEquals(name, "unavailable", r.error())
            assertTrue(name, JSONObject(r.data!!).has(GetApp.OFFER_KEY))
        }
    }

    @Test fun launchFailureSaysNothingHappenedAndWhatToDo() {
        g.launcher.outcome = { LaunchOutcome.FAILED }
        val expected =
            mapOf(
                ToolNames.SET_ALARM to "The clock app didn't accept that alarm, so no alarm was set. You can set it in the Clock app.",
                ToolNames.START_TIMER to
                    "The clock app didn't accept that timer, so no timer is running. You can start it in the Clock app.",
                ToolNames.ADD_CALENDAR_EVENT to
                    "The calendar app didn't open, so nothing was added. You can add the event in your calendar app.",
            )
        for ((name, args) in intentCalls) {
            val r = run(name, args)
            assertFriendlyFailure(r)
            assertEquals(expected.getValue(name), r.message)
            assertNull(r.needsPermission)
        }
    }

    @Test fun openAppLaunchFailures() {
        g.catalog.outcome = LaunchOutcome.FAILED
        val failed = run(ToolNames.OPEN_APP, """{"app_name":"Spotify"}""")
        assertFriendlyFailure(failed)
        assertEquals("Spotify didn't open. Try opening it from your home screen.", failed.message)
        g.catalog.outcome = LaunchOutcome.NO_HANDLER
        val none = run(ToolNames.OPEN_APP, """{"app_name":"Spotify"}""")
        assertFriendlyFailure(none)
        assertEquals("Spotify can't be opened from here.", none.message)
    }

    @Test fun openAppMissingOffersGetApp() {
        val r = run(ToolNames.OPEN_APP, """{"app_name":"Duolingo"}""")
        assertFriendlyFailure(r)
        assertTrue(r.message, r.message.contains("isn't installed"))
    }

    @Test fun getAppWithNoStoreOrBrowser() {
        g.launcher.outcome = { LaunchOutcome.NO_HANDLER }
        val r = run(ToolNames.GET_APP, """{"app_name":"Spotify"}""")
        assertFriendlyFailure(r)
        assertEquals("unavailable", r.error())
    }

    // ---- notes ------------------------------------------------------------------------------------------------------

    @Test fun notesNeedNoPermissionAndWorkWithEverythingDenied() {
        g.permissions.postNotifications = false
        g.permissions.enabled = false
        g.permissions.channel = false
        g.permissions.exact = false
        assertTrue(run(ToolNames.CREATE_NOTE, """{"body":"milk"}""").ok)
        assertTrue(run(ToolNames.LIST_NOTES, "{}").ok)
        val id =
            g.notes.notes
                .single()
                .id
        assertTrue(run(ToolNames.DELETE_NOTE, """{"id":"$id"}""").ok)
    }
}
