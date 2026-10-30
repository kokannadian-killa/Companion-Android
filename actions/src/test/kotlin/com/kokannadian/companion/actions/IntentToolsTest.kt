package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.apps.AppMatcher
import com.kokannadian.companion.actions.notes.JsonFileNoteStore
import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.platform.AppEntry
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.tools.AddCalendarEventTool
import com.kokannadian.companion.actions.tools.AlarmClockApi
import com.kokannadian.companion.actions.tools.CalendarApi
import com.kokannadian.companion.actions.tools.CreateNoteTool
import com.kokannadian.companion.actions.tools.OpenAppTool
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.actions.tools.StartTimerTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration

class IntentToolsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val launcher = FakeLauncher()

    private fun error(r: com.kokannadian.companion.core.tools.ToolResult) = r.data!!.json().getString("error")

    // ---- set_alarm ----

    @Test fun alarmSendsSetAlarmIntentSkippingUi() =
        runBlocking {
            val r = SetAlarmTool(launcher).invoke("""{"hour":7,"minute":5,"label":"gym"}""")
            assertTrue(r.ok)
            assertEquals("Alarm set for 7:05 (gym).", r.message)
            val s = launcher.launched.single()
            assertEquals(AlarmClockApi.ACTION_SET_ALARM, s.action)
            assertEquals(7, s.extras[AlarmClockApi.EXTRA_HOUR])
            assertEquals(5, s.extras[AlarmClockApi.EXTRA_MINUTES])
            assertEquals("gym", s.extras[AlarmClockApi.EXTRA_MESSAGE])
            assertEquals(true, s.extras[AlarmClockApi.EXTRA_SKIP_UI])
        }

    @Test fun alarmArgValidation() =
        runBlocking {
            val t = SetAlarmTool(launcher)
            assertEquals("invalid_args", error(t.invoke("""{"hour":24,"minute":0}""")))
            assertEquals("invalid_args", error(t.invoke("""{"hour":7,"minute":60}""")))
            assertEquals("invalid_args", error(t.invoke("""{"minute":0}""")))
            assertTrue(t.invoke("""{"hour":"6"}""").ok) // minute defaults to 0, numeric strings ok
            assertFalse(
                launcher.launched
                    .last()
                    .extras
                    .containsKey(AlarmClockApi.EXTRA_MESSAGE),
            )
        }

    @Test fun alarmWithoutClockAppIsUnavailable() =
        runBlocking {
            val r = SetAlarmTool(FakeLauncher { LaunchOutcome.NO_HANDLER }).invoke("""{"hour":7,"minute":0}""")
            assertFalse(r.ok)
            assertEquals("unavailable", error(r))
        }

    // ---- start_timer ----

    @Test fun timerSendsLength() =
        runBlocking {
            val r = StartTimerTool(launcher).invoke("""{"seconds":5400,"label":"pasta"}""")
            assertTrue(r.ok)
            assertEquals("Timer started for 1 hour 30 minutes (pasta).", r.message)
            val s = launcher.launched.single()
            assertEquals(AlarmClockApi.ACTION_SET_TIMER, s.action)
            assertEquals(5400, s.extras[AlarmClockApi.EXTRA_LENGTH])
            assertEquals(true, s.extras[AlarmClockApi.EXTRA_SKIP_UI])
        }

    @Test fun timerArgValidation() =
        runBlocking {
            val t = StartTimerTool(launcher)
            assertEquals("invalid_args", error(t.invoke("""{"seconds":0}""")))
            assertEquals("invalid_args", error(t.invoke("""{"seconds":86401}""")))
            assertEquals("invalid_args", error(t.invoke("""{}""")))
            assertTrue(t.invoke("""{"minutes":3}""").ok)
            assertEquals(180, launcher.launched.last().extras[AlarmClockApi.EXTRA_LENGTH])
            assertEquals("1 minute 1 second", StartTimerTool.describeSeconds(61))
        }

    // ---- add_calendar_event ----

    @Test fun calendarOpensPrefilledEditorAndNeedsConfirmation() =
        runBlocking {
            val t = AddCalendarEventTool(launcher, MutableClock())
            assertTrue(t.requiresConfirmation)
            val r = t.invoke("""{"title":"Dentist","start":"2026-10-30T15:00","location":"Main St"}""")
            assertTrue(r.message, r.ok)
            val d = r.data!!.json()
            assertTrue(d.getBoolean("opened_editor"))
            assertFalse(d.getBoolean("saved"))
            assertEquals("2026-10-30T16:00-06:00", d.getString("end"))
            val s = launcher.launched.single()
            assertEquals(CalendarApi.ACTION_INSERT, s.action)
            assertEquals(CalendarApi.EVENTS_URI, s.data)
            assertEquals("Dentist", s.extras[CalendarApi.TITLE])
            assertEquals("Main St", s.extras[CalendarApi.LOCATION])
            val begin = s.extras[CalendarApi.EXTRA_BEGIN] as Long
            assertEquals(Duration.ofHours(1).toMillis(), (s.extras[CalendarApi.EXTRA_END] as Long) - begin)
        }

    @Test fun calendarValidation() =
        runBlocking {
            val t = AddCalendarEventTool(launcher, MutableClock())
            assertEquals("invalid_args", error(t.invoke("""{"start":"2026-10-30T15:00"}""")))
            assertEquals("invalid_args", error(t.invoke("""{"title":"x"}""")))
            assertEquals("invalid_args", error(t.invoke("""{"title":"x","start":"soon"}""")))
            assertEquals("invalid_args", error(t.invoke("""{"title":"x","start":"2026-10-30T15:00","end":"2026-10-30T14:00"}""")))
        }

    // ---- create_note ----

    @Test fun noteIsSavedLocally() =
        runBlocking {
            val store = JsonFileNoteStore(File(tmp.root, JsonFileNoteStore.FILE_NAME))
            val t = CreateNoteTool(store, MutableClock(), Dispatchers.Unconfined) { "n1" }
            val r = t.invoke("""{"title":"Gift ideas","body":"scarf, book"}""")
            assertTrue(r.ok)
            assertEquals("Saved your note \"Gift ideas\".", r.message)
            assertEquals(
                listOf(Note("n1", "Gift ideas", "scarf, book", TEST_NOW.toEpochMilli())),
                JsonFileNoteStore(File(tmp.root, JsonFileNoteStore.FILE_NAME)).all(),
            )
            assertEquals("invalid_args", error(t.invoke("""{"title":"empty"}""")))
        }

    // ---- open_app ----

    private val apps = FakeCatalog.DEFAULT_APPS

    private fun found(q: String) = (AppMatcher.match(q, apps) as AppMatcher.Match.Found).app.label

    @Test fun matcherRanksSensibly() {
        assertEquals("Spotify", found("spotify"))
        assertEquals("Spotify", found("the Spotify app"))
        assertEquals("YouTube", found("youtube"))
        assertEquals("YouTube Music", found("youtube music"))
        assertEquals("Google Maps", found("maps"))
        assertEquals("Chrome", found("browser"))
        assertEquals("Messages", found("texts"))
        assertEquals("Camera", found("cam"))
        assertEquals(AppMatcher.Match.NotFound, AppMatcher.match("zzz", apps))
        val amb = AppMatcher.match("notes", listOf(AppEntry("Keep Notes", "a.keep"), AppEntry("Samsung Notes", "b.notes")))
        assertTrue(amb is AppMatcher.Match.Ambiguous)
    }

    @Test fun openAppLaunchesPackage() =
        runBlocking {
            val catalog = FakeCatalog()
            val r = OpenAppTool(catalog, launcher, Dispatchers.Unconfined).invoke("""{"app_name":"Spotify"}""")
            assertTrue(r.ok)
            assertEquals("Opening Spotify.", r.message)
            assertEquals(listOf("com.spotify.music"), catalog.launched)
        }

    @Test fun missingAppOpensPlayStoreSearchNotInstall() =
        runBlocking {
            val r = OpenAppTool(FakeCatalog(), launcher, Dispatchers.Unconfined).invoke("""{"app_name":"Duolingo"}""")
            assertFalse(r.ok)
            assertEquals("not_installed", error(r))
            assertEquals("market://search?q=Duolingo&c=apps", launcher.launched.single().data)
        }

    @Test fun missingAppWithoutPlayStoreFallsBackToWebThenNotFound() =
        runBlocking {
            val web = FakeLauncher { if (it.data!!.startsWith("market:")) LaunchOutcome.NO_HANDLER else LaunchOutcome.LAUNCHED }
            OpenAppTool(FakeCatalog(), web, Dispatchers.Unconfined).invoke("""{"app_name":"Duo lingo"}""")
            assertEquals("https://play.google.com/store/search?q=Duo+lingo&c=apps", web.launched.single().data)

            val none = OpenAppTool(FakeCatalog(), FakeLauncher { LaunchOutcome.NO_HANDLER }, Dispatchers.Unconfined)
            assertEquals("not_found", error(none.invoke("""{"app_name":"Duolingo"}""")))
            assertEquals("invalid_args", error(none.invoke("""{}""")))
        }
}
