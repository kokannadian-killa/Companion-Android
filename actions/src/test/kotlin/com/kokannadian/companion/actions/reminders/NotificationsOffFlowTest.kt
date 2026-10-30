package com.kokannadian.companion.actions.reminders

import com.kokannadian.companion.core.tools.CallOrigin
import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.provider.AlarmClock
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.ActionsStartup
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.chat.ActionClaims
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
import java.time.LocalDateTime

/**
 * Notifications switched off in Settings, with the real :actions tools and the real ChatController on API 26 and 30 (no
 * runtime notification permission) and 33/34 (permission granted, app switch off). set_reminder never says it's set, saves
 * nothing and shows the "Open settings" card; turning them on and coming back sets it. set_alarm and start_timer hand the
 * job to the clock app, which posts its own alarm/timer notifications, so our switch doesn't affect them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 33, 34])
class NotificationsOffFlowTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val am: AlarmManager = app.getSystemService(AlarmManager::class.java)
    private val nm: NotificationManager = app.getSystemService(NotificationManager::class.java)
    private val sdk = Build.VERSION.SDK_INT

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        ShadowAlarmManager.reset()
        if (sdk >= Build.VERSION_CODES.S) ShadowAlarmManager.setCanScheduleExactAlarms(true)
        if (sdk >= Build.VERSION_CODES.TIRAMISU) shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun tearDown() = ActionsGraph.resetForTests()

    private fun chat() =
        ChatController(
            tools = ToolRegistry(ActionsGraph.get(app).tools),
            parser = IntentParser { LocalDateTime.now() },
            systemPrompt = "t",
            streamChunkDelayMs = 0,
            reactionMs = 0,
        )

    private suspend fun ChatController.remind(): String {
        val r = send("remind me to call mom in 10 minutes")
        return if (state.value.pending is PendingAction.Confirm) respondToConfirmation(true) else r
    }

    private fun stored() =
        ActionsGraph
            .get(app)
            .reminderEngine.store
            .all()

    private fun ChatController.toolTexts() =
        history.filter { it.role == ChatMessage.Role.TOOL && it.toolName == ToolNames.SET_REMINDER }.map { it.content }

    private fun ToolResult.error(): String? = data?.let { JSONObject(it).optString("error", null) }

    /** The app is blocked while its Reminders channel exists and is still on (the channel alone can't let it through). */
    private fun blockAppKeepChannelOn() {
        nm.createNotificationChannel(
            NotificationChannel(AndroidReminderNotifier.CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH),
        )
        shadowOf(nm).setNotificationsEnabled(false)
    }

    private fun tool(name: String) = ActionsGraph.get(app).tools.first { it.name == name }

    private fun assertBlockedCard(
        c: ChatController,
        reply: String,
        settings: String = CompanionPermission.NOTIFICATION_SETTINGS,
        prompt: String = PersonaLines.NOTIFICATIONS_OFF_PROMPT,
        error: String = "notifications_disabled",
    ) {
        val card = c.state.value.pending as PendingAction.Permission
        assertEquals("API $sdk", settings, card.permission)
        assertEquals(prompt, card.prompt)
        assertFalse("API $sdk never claims it's set: $reply", ActionClaims.claimsDone(reply))
        assertTrue("API $sdk: nothing saved", stored().isEmpty())
        assertTrue("API $sdk: nothing armed", shadowOf(am).scheduledAlarms.isEmpty())
        c.toolTexts().forEach {
            assertTrue(it, it.contains("\"ok\":false"))
            assertTrue(it, it.contains(error))
            assertFalse(it, Regex("""(?i)reminder set|\bis set\b""").containsMatchIn(it))
        }
    }

    @Test fun appBlockedWithChannelStillOnShowsOpenSettingsAndSavesNothing() =
        runBlocking {
            blockAppKeepChannelOn()
            val c = chat()
            assertBlockedCard(c, c.remind())
        }

    @Test fun turningThemOnInSettingsThenComingBackSetsIt() =
        runBlocking {
            blockAppKeepChannelOn()
            val c = chat()
            c.remind()
            shadowOf(nm).setNotificationsEnabled(true) // the user flips the switch on the settings page
            val reply = c.onPermissionResult(granted = true)
            assertNull(c.state.value.pending)
            assertTrue("API $sdk: $reply", ActionClaims.claimsDone(reply))
            assertEquals(1, stored().size)
        }

    @Test fun comingBackStillBlockedSavesNothingAndNeverSaysSet() =
        runBlocking {
            blockAppKeepChannelOn()
            val c = chat()
            c.remind()
            val reply = c.onPermissionResult(granted = false)
            assertNull(c.state.value.pending)
            assertFalse(reply, ActionClaims.claimsDone(reply))
            assertTrue(stored().isEmpty())
            assertTrue(shadowOf(am).scheduledAlarms.isEmpty())
        }

    @Test fun remindersChannelBlockedWithTheAppOnShowsTheChannelCard() =
        runBlocking {
            nm.createNotificationChannel(
                NotificationChannel(AndroidReminderNotifier.CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_NONE),
            )
            val c = chat()
            assertBlockedCard(
                c,
                c.remind(),
                settings = CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS,
                prompt = PersonaLines.REMINDERS_CHANNEL_OFF,
                error = "reminders_channel_disabled",
            )
        }

    @Test fun channelBlockedToolResultNamesTheChannelSettingsPage() =
        runBlocking {
            nm.createNotificationChannel(
                NotificationChannel(AndroidReminderNotifier.CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_NONE),
            )
            val r = tool(ToolNames.SET_REMINDER).invoke("""{"text":"call mom","in_minutes":10}""", CallOrigin.MODEL)
            assertFalse(r.ok)
            assertEquals(AndroidPermissionNames.CHANNEL_NOTIFICATION_SETTINGS, r.needsPermission)
            assertEquals("reminders_channel_disabled", r.error())
            assertEquals(PersonaLines.REMINDERS_CHANNEL_OFF, r.message)
            assertTrue(stored().isEmpty())
            assertTrue(shadowOf(am).scheduledAlarms.isEmpty())
        }

    @Test fun toolResultNamesTheSettingsPageAndKeepsItsErrorCode() =
        runBlocking {
            blockAppKeepChannelOn()
            val r = tool(ToolNames.SET_REMINDER).invoke("""{"text":"call mom","in_minutes":10}""", CallOrigin.MODEL)
            assertFalse(r.ok)
            assertEquals(AndroidPermissionNames.APP_NOTIFICATION_SETTINGS, r.needsPermission)
            assertEquals("notifications_disabled", r.error())
            assertTrue(r.message, r.message.contains("Nothing was saved"))
            assertTrue(stored().isEmpty())
        }

    @Test fun alarmsAndTimersRingInTheClockAppSoOurSwitchDoesNotBlockThem() =
        runBlocking {
            blockAppKeepChannelOn()
            val alarm = tool(ToolNames.SET_ALARM).invoke("""{"hour":7,"minute":30}""", CallOrigin.MODEL)
            assertTrue("API $sdk: ${alarm.message}", alarm.ok)
            assertNull(alarm.needsPermission)
            assertEquals(AlarmClock.ACTION_SET_ALARM, shadowOf(app).nextStartedActivity.action)
            val timer = tool(ToolNames.START_TIMER).invoke("""{"seconds":300}""", CallOrigin.MODEL)
            assertTrue("API $sdk: ${timer.message}", timer.ok)
            assertNull(timer.needsPermission)
            assertEquals(AlarmClock.ACTION_SET_TIMER, shadowOf(app).nextStartedActivity.action)
        }
}
