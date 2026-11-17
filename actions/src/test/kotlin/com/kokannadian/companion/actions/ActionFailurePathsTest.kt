package com.kokannadian.companion.actions

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.notes.NoteStore
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.platform.AppEntry
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.reminders.ToolCopy
import com.kokannadian.companion.actions.tools.CreateNoteTool
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * feature/action-failure-paths: every "the phone says no" path of the action tools ends in a friendly ok=false result
 * (never a throw, nothing half-done) whose screen text ([ToolResult.display], written by [ToolCopy]) is the tool's
 * own English word for word in English and French in fr-CA / fr-FR. The model-facing English ([ToolResult.message] /
 * data) is unchanged and pinned by [ModelFacingTextGoldenTest]. One test per path; docs/TOOL-DENIALS.md has the matrix.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActionFailurePathsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale): Resources =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) }).resources

    private val en = res(Locale.US)
    private val fr = listOf(res(Locale.CANADA_FRENCH), res(Locale.FRANCE))

    private val g = TestGraph()

    private fun run(
        name: String,
        args: String,
    ): ToolResult =
        runBlocking {
            g.graph.tools
                .first { it.name == name }
                .invoke(args, CallOrigin.MODEL)
        }

    private fun ToolResult.error(): String? = data?.let { JSONObject(it).optString("error", null) }

    /** ok=false, plain words, English display == the model's message, and a French display that really is French. */
    private fun assertFriendly(
        r: ToolResult,
        english: String,
        french: String,
    ) {
        assertFalse(r.message, r.ok)
        assertEquals("model-facing English unchanged", english, r.message)
        assertNotNull("${r.message}: no display text", r.display)
        assertEquals("English screen text = the tool's English", english, ToolCopy.result(en, r))
        for (f in fr) {
            val s = ToolCopy.result(f, r)
            assertEquals(french, s)
            assertNotEquals("still English", english, s)
        }
    }

    private val remind = """{"text":"call mom","in_minutes":10}"""

    private companion object {
        const val CHANNEL_OFF_FR =
            "Les rappels sont désactivés. Touche Ouvrir les paramètres et active Rappels. " +
                "Si tu reviens d'ici deux minutes après avoir autorisé, je le crée. Sinon, redemande-moi."
        const val CHANNEL_STILL_OFF_FR =
            "Les notifications sont activées maintenant, mais Rappels est toujours désactivé, donc je ne l'ai pas créé. " +
                "Touche Ouvrir les paramètres et active Rappels."
    }

    // 1. Calendar permission denied (incl. "don't ask again"): add_calendar_event uses no calendar permission at all.
    @Test fun calendarPermissionDeniedIsNeverAskedFor() {
        val r = run(ToolNames.ADD_CALENDAR_EVENT, """{"title":"Dentist","start":"2026-10-30T09:00"}""")
        assertTrue(r.message, r.ok)
        assertNull("no READ/WRITE_CALENDAR: the calendar app saves the event", r.needsPermission)
        assertEquals(1, g.launcher.launched.size)
    }

    // 2. Notification permission denied (POST_NOTIFICATIONS, 13+), notifications off in Settings, Reminders channel off.
    @Test fun notificationPermissionDeniedForReminders() {
        g.permissions.postNotifications = false
        val r = run(ToolNames.SET_REMINDER, remind)
        assertEquals(AndroidPermissionNames.POST_NOTIFICATIONS, r.needsPermission)
        assertFriendly(
            r,
            "I need permission to show notifications so your reminder can pop up.",
            "J'ai besoin de ta permission pour afficher des notifications, sinon ton rappel ne pourra pas s'afficher.",
        )
        assertTrue("nothing saved", g.store.map.isEmpty())
    }

    @Test fun notificationsOffInSettingsForReminders() {
        g.permissions.enabled = false
        val r = run(ToolNames.SET_REMINDER, remind)
        assertEquals("notifications_disabled", r.error())
        assertFriendly(
            r,
            "Notifications are turned off for this app in Settings, so I can't show reminders. Nothing was saved.",
            "Les notifications sont désactivées pour cette appli dans les Paramètres, donc je ne peux pas afficher de rappels. " +
                "Rien n'a été enregistré.",
        )
        assertTrue(g.store.map.isEmpty())
    }

    @Test fun remindersChannelOffForReminders() {
        g.permissions.channel = false
        val r = run(ToolNames.SET_REMINDER, remind)
        assertEquals("reminders_channel_disabled", r.error())
        assertFriendly(
            r,
            "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. " +
                "If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again.",
            CHANNEL_OFF_FR,
        )
        assertTrue(g.store.map.isEmpty())
    }

    /** The settings prompt is 264 dp wide: keep the French short (Persona review on #385: 253 chars ran 7–8 lines). */
    @Test fun remindersChannelOffFrenchFitsThePrompt() {
        for (f in fr) {
            for (id in listOf(R.string.actions_tool_reminders_channel_off, R.string.actions_tool_reminders_channel_still_off)) {
                val s = f.getString(id)
                assertTrue("${s.length} chars: $s", s.length <= 170)
                assertFalse(
                    "names the card's real button, not Allow: $s",
                    Regex("""\bAutoriser\b""").containsMatchIn(s),
                )
                assertTrue(s, s.contains("Ouvrir les paramètres"))
            }
            assertEquals(CHANNEL_OFF_FR, f.getString(R.string.actions_tool_reminders_channel_off))
            assertEquals(CHANNEL_STILL_OFF_FR, f.getString(R.string.actions_tool_reminders_channel_still_off))
        }
    }

    /** The prompt says "active Rappels": the channel the user finds in Android's settings must have that name in French. */
    @Test fun frenchChannelNameMatchesTheWordInThePrompt() {
        assertEquals("Reminders", en.getString(R.string.actions_reminder_channel_name))
        assertTrue(en.getString(R.string.actions_tool_reminders_channel_off).contains("turn on Reminders"))
        for (f in fr) {
            val name = f.getString(R.string.actions_reminder_channel_name)
            assertEquals("Rappels", name)
            assertTrue(f.getString(R.string.actions_tool_reminders_channel_off).contains("active $name."))
        }
    }

    // Success line of set_reminder in French, incl. the inexact-alarm delay note (feature/action-failure-paths review).
    @Test fun reminderSetSuccessLineInFrench() {
        val r = run(ToolNames.SET_REMINDER, remind)
        assertTrue(r.message, r.ok)
        assertEquals(r.message, ToolCopy.result(en, r))
        val at = ToolCopy.whenText(fr[0], g.clock.instant().plusSeconds(600), g.clock.instant(), g.clock.zone)
        for (f in fr) assertEquals("Rappel créé\u00A0: «\u202Fcall mom\u202F» $at.", ToolCopy.result(f, r))
    }

    @Test fun repeatingReminderSetSuccessLineInFrench() {
        val r = run(ToolNames.SET_REMINDER, """{"text":"pills","in_minutes":10,"repeat":{"freq":"daily"}}""")
        assertTrue(r.message, r.ok)
        assertTrue(r.message, r.message.endsWith(", every day."))
        assertEquals(r.message, ToolCopy.result(en, r))
        for (f in fr) {
            val s = ToolCopy.result(f, r)
            assertTrue(s, s.startsWith("Rappel créé\u00A0: «\u202Fpills\u202F» ") && s.endsWith(", chaque jour."))
        }
    }

    @Test fun inexactReminderSetLateNoteInFrench() {
        g.permissions.exact = false
        g.scheduler.exact = false
        run(ToolNames.SET_REMINDER, remind) // the first time asks for exact alarms once; then it's set inexact
        val r = run(ToolNames.SET_REMINDER, remind)
        assertTrue(r.message, r.ok)
        assertTrue(r.message, r.message.contains("may be up to about an hour late, or later while the phone is asleep"))
        assertEquals("English screen text = the model's text", r.message, ToolCopy.result(en, r))
        for (f in fr) {
            val s = ToolCopy.result(f, r)
            assertTrue(s, s.startsWith("Rappel créé\u00A0: «\u202Fcall mom\u202F» "))
            assertTrue(
                s,
                s.endsWith(
                    ". Sans l'autorisation Alarmes et rappels, il peut avoir jusqu'à environ une heure de retard, ou plus quand " +
                        "le téléphone est en veille\u00A0: active-la pour this app dans les Paramètres pour qu'il sonne à l'heure.",
                ),
            )
        }
    }

    // 3. Exact alarms not allowed: asked once (friendly card text), then set inexact with the delay note.
    @Test fun exactAlarmNotAllowedAsksOnceThenGoesInexact() {
        g.permissions.exact = false
        g.scheduler.exact = false
        val first = run(ToolNames.SET_REMINDER, remind)
        assertEquals(AndroidPermissionNames.SCHEDULE_EXACT_ALARM, first.needsPermission)
        assertFriendly(
            first,
            "Allow alarms & reminders so your reminder goes off right on time.",
            "Autorise les alarmes et rappels pour que ton rappel sonne pile à l'heure.",
        )
        assertTrue(g.store.map.isEmpty())
        val second = run(ToolNames.SET_REMINDER, remind)
        assertTrue(second.message, second.ok)
        assertTrue(second.message, second.message.contains("may be up to about an hour late"))
        assertFalse(JSONObject(second.data!!).getBoolean("exact"))
    }

    @Test fun alarmManagerRefusingRollsBackWithAFriendlyLine() {
        g.scheduler.failSchedule = { SecurityException("exact alarm access revoked") }
        val r = run(ToolNames.SET_REMINDER, remind)
        assertFriendly(
            r,
            "I couldn't schedule that reminder, so I didn't save it. Please try again.",
            "Je n'ai pas pu programmer ce rappel, donc je ne l'ai pas enregistré. Réessaie.",
        )
        assertTrue(g.store.map.isEmpty())
        assertTrue(g.scheduler.scheduled.isEmpty())
    }

    // 4. No clock app for ACTION_SET_ALARM / ACTION_SET_TIMER (ActivityNotFoundException / no handler), or it refused.
    @Test fun noClockAppForAlarm() {
        g.launcher.outcome = { LaunchOutcome.NO_HANDLER }
        val r = run(ToolNames.SET_ALARM, """{"hour":7,"minute":30}""")
        assertEquals("unavailable", r.error())
        assertFriendly(
            r,
            "I couldn't find a clock app that can set alarms.",
            "Je n'ai pas trouvé d'appli Horloge qui peut régler des alarmes.",
        )
    }

    @Test fun noClockAppForTimer() {
        g.launcher.outcome = { LaunchOutcome.NO_HANDLER }
        val r = run(ToolNames.START_TIMER, """{"seconds":300}""")
        assertEquals("unavailable", r.error())
        assertFriendly(
            r,
            "I couldn't find a clock app that can run timers.",
            "Je n'ai pas trouvé d'appli Horloge qui peut lancer des minuteries.",
        )
    }

    @Test fun clockAppRefusingAlarmOrTimer() {
        g.launcher.outcome = { LaunchOutcome.FAILED }
        assertFriendly(
            run(ToolNames.SET_ALARM, """{"hour":7,"minute":30}"""),
            "The clock app didn't accept that alarm, so no alarm was set. You can set it in the Clock app.",
            "L'appli Horloge n'a pas accepté cette alarme, donc aucune alarme n'a été réglée. Tu peux la régler dans l'appli Horloge.",
        )
        assertFriendly(
            run(ToolNames.START_TIMER, """{"seconds":300}"""),
            "The clock app didn't accept that timer, so no timer is running. You can start it in the Clock app.",
            "L'appli Horloge n'a pas accepté cette minuterie, donc aucune minuterie n'est en cours. Tu peux la lancer dans l'appli Horloge.",
        )
    }

    // 5. No calendar app / provider to handle ACTION_INSERT, or it failed to open.
    @Test fun noCalendarApp() {
        g.launcher.outcome = { LaunchOutcome.NO_HANDLER }
        val r = run(ToolNames.ADD_CALENDAR_EVENT, """{"title":"Dentist","start":"2026-10-30T09:00"}""")
        assertEquals("unavailable", r.error())
        assertFriendly(r, "I couldn't find a calendar app on this phone.", "Je n'ai pas trouvé d'appli de calendrier sur ce téléphone.")
    }

    @Test fun calendarAppDidntOpen() {
        g.launcher.outcome = { LaunchOutcome.FAILED }
        assertFriendly(
            run(ToolNames.ADD_CALENDAR_EVENT, """{"title":"Dentist","start":"2026-10-30T09:00"}"""),
            "The calendar app didn't open, so nothing was added. You can add the event in your calendar app.",
            "L'appli de calendrier ne s'est pas ouverte, donc rien n'a été ajouté. Tu peux ajouter l'événement dans ton appli de calendrier.",
        )
    }

    // 6. App to open isn't installed / has no launch intent / threw; several match; a store link with no handler.
    @Test fun appToOpenIsNotInstalled() {
        val r = run(ToolNames.OPEN_APP, """{"app_name":"Duolingo"}""")
        assertFriendly(r, "Duolingo isn't installed.", "L'appli Duolingo n'est pas installée.")
        assertTrue("get_app offered", JSONObject(r.data!!).has("get_app"))
        assertTrue(g.catalog.launched.isEmpty())
    }

    @Test fun appToOpenHasNoLaunchIntent() {
        g.catalog.outcome = LaunchOutcome.NO_HANDLER
        assertFriendly(
            run(ToolNames.OPEN_APP, """{"app_name":"Spotify"}"""),
            "Spotify can't be opened from here.",
            "L'appli Spotify ne peut pas être ouverte d'ici.",
        )
    }

    @Test fun appToOpenThrows() {
        g.catalog.outcome = LaunchOutcome.FAILED
        assertFriendly(
            run(ToolNames.OPEN_APP, """{"app_name":"Spotify"}"""),
            "Spotify didn't open. Try opening it from your home screen.",
            "L'appli Spotify ne s'est pas ouverte. Essaie de l'ouvrir depuis ton écran d'accueil.",
        )
    }

    @Test fun severalAppsMatch() {
        g.catalog.apps = listOf(AppEntry("Notes", "a.notes"), AppEntry("Notes Pro", "b.notes"))
        val r = run(ToolNames.OPEN_APP, """{"app_name":"note"}""")
        assertEquals("ambiguous", r.error())
        assertFriendly(
            r,
            "I found a few: Notes, Notes Pro. Which one?",
            "J'en ai trouvé plusieurs\u00A0: Notes, Notes Pro. Laquelle\u202F?",
        )
        assertTrue("nothing opened on an unclear match", g.catalog.launched.isEmpty())
    }

    @Test fun storeLinkWithNoHandler() {
        g.launcher.outcome = { LaunchOutcome.NO_HANDLER }
        val r = run(ToolNames.GET_APP, """{"app_name":"Spotify"}""")
        assertEquals("unavailable", r.error())
        assertFriendly(r, "I couldn't open the Play Store on this phone.", "Je n'ai pas pu ouvrir le Play Store sur ce téléphone.")
    }

    // 7. A reminder whose time has already passed: refused (past the 1-minute grace), nothing saved; within it, fires soon.
    @Test fun reminderTimeAlreadyPassed() {
        val zone = g.clock.zone
        val past =
            g.clock
                .instant()
                .minusSeconds(3_600)
                .atZone(zone)
                .toLocalDateTime()
                .withSecond(0)
                .withNano(0)
        val r = run(ToolNames.SET_REMINDER, """{"text":"call mom","at":"$past"}""")
        assertEquals("invalid_args", r.error())
        assertFriendly(r, "That time has already passed.", "Cette heure est déjà passée.")
        assertTrue(g.store.map.isEmpty())
        assertTrue(g.scheduler.scheduled.isEmpty())
        val justNow =
            g.clock
                .instant()
                .minusSeconds(30)
                .atZone(zone)
                .toLocalDateTime()
        assertTrue(
            "inside the grace window it is set to fire right away",
            run(ToolNames.SET_REMINDER, """{"text":"x","at":"$justNow"}""").ok,
        )
    }

    // 8. The approval card dismissed / cancelled mid-action (or the screen recreated while it is up): nothing runs.
    @Test fun dismissedApprovalCardRunsNothing() =
        runBlocking {
            val reg = ToolRegistry(g.graph.tools, clock = { g.clock.millis() })
            val calls =
                listOf(
                    ToolNames.SET_REMINDER to remind,
                    ToolNames.SET_ALARM to """{"hour":7,"minute":30}""",
                    ToolNames.START_TIMER to """{"seconds":300}""",
                    ToolNames.ADD_CALENDAR_EVENT to """{"title":"Dentist","start":"2026-10-30T09:00"}""",
                    ToolNames.CREATE_NOTE to """{"body":"milk"}""",
                    ToolNames.OPEN_APP to """{"app_name":"Spotify"}""",
                    ToolNames.GET_APP to """{"app_name":"Duolingo"}""",
                )
            for ((name, args) in calls) {
                val card = reg.dispatch(name, args, CallOrigin.MODEL)
                val req = card.approvalRequest
                assertNotNull(name, req)
                req!!
                assertFalse(name, card.ok)
                assertTrue("$name: dismissing drops the request", reg.deny(req.id))
                assertNull("$name: a dismissed card can't be approved later", reg.approve(req.id))
                // A recreated screen asks again with a fresh card instead of running the old one.
                val again = reg.dispatch(name, args, CallOrigin.MODEL)
                assertNotNull(name, again.approvalRequest)
                assertNotEquals(name, req.id, again.approvalRequest!!.id)
                reg.deny(again.approvalRequest!!.id)
            }
            assertTrue("no reminder", g.store.map.isEmpty())
            assertTrue("no alarm armed", g.scheduler.scheduled.isEmpty())
            assertTrue("no clock / calendar / store intent", g.launcher.launched.isEmpty())
            assertTrue("no app opened", g.catalog.launched.isEmpty())
            assertTrue("no note", g.notes.notes.isEmpty())
        }

    // Other: the note store throwing (disk full / SecurityException on the app's own file).
    @Test fun noteSaveFailure() {
        val failing =
            object : NoteStore {
                override fun add(note: Note) = throw SecurityException("read-only storage")

                override fun all() = emptyList<Note>()

                override fun remove(id: String): Note? = null
            }
        val r = runBlocking { CreateNoteTool(failing, g.clock, Dispatchers.Unconfined).invoke("""{"body":"milk"}""", CallOrigin.MODEL) }
        assertEquals("internal", r.error())
        assertFriendly(r, "Something went wrong saving that note.", "Un problème est survenu pendant l'enregistrement de cette note.")
    }
}
