package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.tools.SetReminderArgs
import com.kokannadian.companion.actions.tools.SetReminderTool
import com.kokannadian.companion.core.tools.CallOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration

class SetReminderToolTest {
    private fun parse(json: String) = SetReminderArgs.parse(json, TEST_NOW, TEST_ZONE)

    private fun invalid(json: String): String =
        try {
            parse(json)
            fail("expected invalid: $json")
            ""
        } catch (e: InvalidArgsException) {
            e.userMessage
        }

    @Test fun parsesInMinutes() {
        val a = parse("""{"text":"stretch","in_minutes":2}""")
        assertEquals("stretch", a.text)
        assertEquals(TEST_NOW.plus(Duration.ofMinutes(2)), a.triggerAt)
        assertEquals(Repeat.NONE, a.repeat)
    }

    @Test fun parsesLocalIsoInDeviceZoneAndAliases() {
        val a = parse("""{"message":"call mom","time":"2026-10-29T18:00"}""")
        assertEquals("call mom", a.text)
        assertEquals(TEST_NOW.plus(Duration.ofHours(4)), a.triggerAt)
        assertEquals(TEST_NOW.plus(Duration.ofHours(4)), parse("""{"text":"x","at":"2026-10-30T00:00:00Z"}""").triggerAt)
        assertEquals(TEST_NOW.plus(Duration.ofHours(4)), parse("""{"text":"x","at":"2026-10-29 18:00"}""").triggerAt)
    }

    @Test fun numericStringsAndRepeat() {
        assertEquals(TEST_NOW.plus(Duration.ofMinutes(5)), parse("""{"text":"x","in_minutes":"5"}""").triggerAt)
        assertEquals(Repeat.DAILY, parse("""{"text":"x","in_minutes":5,"repeat":"Daily"}""").repeat)
        assertEquals(Repeat.WEEKLY, parse("""{"text":"x","in_minutes":5,"repeat":"weekly"}""").repeat)
    }

    /**
     * The JSON objects IntentParser emits for "every day" / "daily", "every weekday",
     * "every Monday" / "every Friday", and "weekly" must be accepted by SetReminderArgs
     * (RepeatArg) — the same parser SetReminderTool uses. Do not invent a second format.
     */
    @Test fun offlineParserRepeatShapesRoundTrip() {
        assertEquals(
            Repeat.DAILY,
            parse("""{"text":"take my pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""").repeat,
        )
        assertEquals(
            Repeat.WEEKDAYS,
            parse("""{"text":"take the train","at":"2026-10-30T08:00","repeat":{"freq":"weekdays"}}""").repeat,
        )
        val mon =
            parse("""{"text":"pay rent","at":"2026-11-02T10:00","repeat":{"freq":"weekly","days":["MON"]}}""")
        assertEquals(Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY)), mon.repeat)
        val fri =
            parse("""{"text":"submit hours","at":"2026-10-30T16:00","repeat":{"freq":"weekly","days":["FRI"]}}""")
        assertEquals(Repeat(Freq.WEEKLY, setOf(DayOfWeek.FRIDAY)), fri.repeat)
        assertEquals(
            Repeat.WEEKLY,
            parse("""{"text":"water the plants","at":"2026-10-29T21:00","repeat":{"freq":"weekly"}}""").repeat,
        )
        assertEquals(Repeat.NONE, parse("""{"text":"call mom","at":"2026-10-29T18:00"}""").repeat)
    }

    @Test fun justPassedTimeFiresSoon() {
        val a = parse("""{"text":"x","at":"2026-10-29T13:59:30"}""")
        assertTrue(a.triggerAt.isAfter(TEST_NOW))
        assertTrue(a.triggerAt.isBefore(TEST_NOW.plusSeconds(10)))
    }

    @Test fun rejectsBadArgs() {
        assertEquals("What should I remind you about?", invalid("""{"in_minutes":2}"""))
        assertEquals("What should I remind you about?", invalid("""{"text":"   ","in_minutes":2}"""))
        assertEquals("When should I remind you?", invalid("""{"text":"x"}"""))
        invalid("""{"text":"x","in_minutes":0}""")
        invalid("""{"text":"x","in_minutes":525601}""")
        invalid("""{"text":"x","in_minutes":1.5}""")
        invalid("""{"text":"x","in_minutes":2,"at":"2026-10-29T18:00"}""")
        invalid("""{"text":"x","at":"tomorrow-ish"}""")
        assertEquals("That time has already passed.", invalid("""{"text":"x","at":"2026-10-29T09:00"}"""))
        invalid("""{"text":"x","at":"2027-12-01T09:00"}""")
        invalid("""{"text":"x","in_minutes":2,"repeat":"hourly"}""")
        invalid("""not json""")
    }

    private fun tool(g: TestGraph) = SetReminderTool(g.engine, g.permissions, g.prompt, Dispatchers.Unconfined, newId = { "r1" })

    @Test fun schedulesExactAndReturnsData() =
        runBlocking {
            val g = TestGraph()
            val r = tool(g).invoke("""{"text":"stretch","in_minutes":2}""", CallOrigin.MODEL)
            assertTrue(r.message, r.ok)
            assertNull(r.needsPermission)
            assertEquals("Reminder set: \"stretch\" at 2:02 PM today.", r.message)
            val d = r.data!!.json()
            assertEquals("r1", d.getString("id"))
            assertEquals("2026-10-29T14:02-06:00", d.getString("at"))
            assertTrue(d.getBoolean("exact"))
            assertEquals(TEST_NOW.plusSeconds(120).toEpochMilli(), g.scheduler.scheduled["r1"])
            assertEquals("stretch", g.store.get("r1")!!.text)
        }

    @Test fun api33WithoutNotificationPermissionAsksForIt() =
        runBlocking {
            val g = TestGraph(permissions = FakePermissions(sdkInt = 33, postNotifications = false))
            val r = tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertFalse(r.ok)
            assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
            assertEquals("needs_permission", r.data!!.json().getString("error"))
            assertTrue("nothing scheduled", g.scheduler.scheduled.isEmpty() && g.store.all().isEmpty())
        }

    @Test fun notificationsSwitchedOffAsksToOpenSettingsNotForAPermission() =
        runBlocking {
            // API 26 / 30: no runtime permission (canPostNotifications is true), app switch off, channel still on.
            for (sdk in listOf(26, 30, 33, 35)) {
                val g = TestGraph(permissions = FakePermissions(sdkInt = sdk, enabled = false, channel = true))
                val r = tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
                assertFalse("API $sdk", r.ok)
                assertEquals("API $sdk", AndroidPermissionNames.APP_NOTIFICATION_SETTINGS, r.needsPermission)
                assertEquals("notifications_disabled", r.data!!.json().getString("error"))
                assertFalse(r.message, Regex("(?i)reminder set").containsMatchIn(r.message))
                assertTrue("API $sdk: nothing saved", g.scheduler.scheduled.isEmpty() && g.store.all().isEmpty())
            }
        }

    @Test fun remindersChannelOffAloneNamesTheChannelSettingsAndSavesNothing() =
        runBlocking {
            for (sdk in listOf(26, 30, 33, 35)) {
                val g = TestGraph(permissions = FakePermissions(sdkInt = sdk, enabled = true, channel = false))
                val r = tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
                assertFalse("API $sdk", r.ok)
                assertEquals("API $sdk", AndroidPermissionNames.CHANNEL_NOTIFICATION_SETTINGS, r.needsPermission)
                assertEquals("android.settings.CHANNEL_NOTIFICATION_SETTINGS", r.needsPermission)
                assertEquals("reminders_channel_disabled", r.data!!.json().getString("error"))
                assertFalse(r.message, Regex("(?i)reminder set").containsMatchIn(r.message))
                assertTrue("API $sdk: nothing saved", g.scheduler.scheduled.isEmpty() && g.store.all().isEmpty())
            }
        }

    @Test fun exactAlarmAskedOnceThenInexactFallback() =
        runBlocking {
            val g = TestGraph(permissions = FakePermissions(sdkInt = 31, exact = false), scheduler = FakeScheduler(exact = false))
            val first = tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertFalse(first.ok)
            assertEquals(AndroidPermissionNames.SCHEDULE_EXACT_ALARM, first.needsPermission)
            assertTrue(g.prompt.asked)
            assertTrue(g.scheduler.scheduled.isEmpty())

            val second = tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertTrue(second.ok)
            assertNull(second.needsPermission)
            assertFalse(second.data!!.json().getBoolean("exact"))
            assertTrue(second.message, second.message.contains("may be up to about an hour late, or later while the phone is asleep"))
        }

    @Test fun inexactNoteUsesTheAppLabelNotAHardcodedName() =
        runBlocking {
            val g = TestGraph(permissions = FakePermissions(sdkInt = 34, exact = false), scheduler = FakeScheduler(exact = false))
            g.prompt.asked = true
            val t = SetReminderTool(g.engine, g.permissions, g.prompt, Dispatchers.Unconfined, appName = { "Zed" })
            val r = t.invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertTrue(r.ok)
            assertTrue(r.message, r.message.contains("turn it on for Zed in Settings"))
            assertFalse(r.message, r.message.contains("Companion"))
        }

    @Test fun exactGrantedAfterPromptIsExact() =
        runBlocking {
            val g = TestGraph(permissions = FakePermissions(sdkInt = 34, exact = false))
            tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            g.permissions.exact = true
            val r = tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertTrue(r.ok)
            assertTrue(r.data!!.json().getBoolean("exact"))
        }

    @Test fun api30SkipsBothRuntimeChecks() =
        runBlocking {
            // Below 31 DevicePermissions reports exact=true and notifications granted; sdk gate must not ask anyway.
            val g = TestGraph(permissions = FakePermissions(sdkInt = 30, exact = false))
            val r = tool(g).invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertTrue(r.ok)
            assertFalse(g.prompt.asked)
        }

    @Test fun invalidArgsAreReportedNotThrown() =
        runBlocking {
            val r = tool(TestGraph()).invoke("""{"text":"x"}""", CallOrigin.MODEL)
            assertFalse(r.ok)
            assertEquals("When should I remind you?", r.message)
            assertEquals("invalid_args", r.data!!.json().getString("error"))
        }
}
