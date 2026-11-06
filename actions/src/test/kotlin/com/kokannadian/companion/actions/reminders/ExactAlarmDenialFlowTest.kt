package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.ActionsStartup
import com.kokannadian.companion.chat.ActionClaims
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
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
 * set_reminder with the real :actions tools and the real ChatController on Android 14 and 15, where
 * SCHEDULE_EXACT_ALARM is denied by default for new installs: a "no" to the exact-alarm card still sets the reminder
 * (inexact, ok, with the "may be up to about an hour late, or later while the phone is asleep" note), never "Permission denied"; with exact alarms
 * allowed it is exact with its inexact safety net and no note.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class ExactAlarmDenialFlowTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val am: AlarmManager = app.getSystemService(AlarmManager::class.java)

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        ShadowAlarmManager.reset()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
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

    /** Asks for a reminder and taps Allow on its approval card if the policy shows one. */
    private suspend fun ChatController.remind(): String {
        val r = send("remind me to call mom in 10 minutes")
        return if (state.value.pending is PendingAction.Confirm) respondToConfirmation(true) else r
    }

    private fun alarms() = shadowOf(am).scheduledAlarms

    private fun ShadowAlarmManager.ScheduledAlarm.isExact() = windowLengthMs == ShadowAlarmManager.WINDOW_EXACT

    private fun ChatController.lastToolText() =
        history.last { it.role == ChatMessage.Role.TOOL && it.toolName == ToolNames.SET_REMINDER }.content

    @Test fun deniedExactAlarmsStillSetTheReminderWithTheLateNote() =
        runBlocking {
            ShadowAlarmManager.setCanScheduleExactAlarms(false)
            val c = chat()
            c.remind()
            val card = c.state.value.pending as PendingAction.Permission
            assertEquals(Manifest.permission.SCHEDULE_EXACT_ALARM, card.permission)
            assertTrue("nothing scheduled before the answer", alarms().isEmpty())
            val reply = c.onPermissionResult(granted = false)
            assertNull(c.state.value.pending)
            assertTrue(reply, ActionClaims.claimsDone(reply))
            assertTrue("chat shows the late caveat: $reply", reply.contains("up to about an hour late"))
            assertTrue("chat shows Settings how-to (QA #262): $reply", reply.contains(PersonaLines.INEXACT_REMINDER_CAVEAT))
            val tool = c.lastToolText()
            assertTrue(tool, tool.contains("\"ok\":true"))
            assertTrue(tool, tool.contains("may be up to about an hour late, or later while the phone is asleep"))
            assertFalse(tool, tool.contains("Permission denied"))
            assertEquals("one inexact alarm, no exact backup pair", 1, alarms().size)
            assertFalse(alarms().single().isExact())
        }

    @Test fun theNextReminderDoesNotAskAgainAndIsStillOk() =
        runBlocking {
            ShadowAlarmManager.setCanScheduleExactAlarms(false)
            val c = chat()
            c.remind()
            c.onPermissionResult(granted = false)
            val second = c.remind()
            assertNull("asked once only", c.state.value.pending)
            assertTrue(second, ActionClaims.claimsDone(second))
            assertTrue(c.lastToolText().contains("may be up to about an hour late, or later while the phone is asleep"))
        }

    @Test fun allowedExactAlarmsAreExactWithASafetyNetAndNoNote() =
        runBlocking {
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
            val c = chat()
            val reply = c.remind()
            assertNull("no exact-alarm card when it is allowed", c.state.value.pending)
            assertTrue(reply, ActionClaims.claimsDone(reply))
            assertFalse(c.lastToolText().contains("late"))
            assertEquals(2, alarms().size)
            assertEquals(1, alarms().count { it.isExact() })
        }

    @Test fun turningExactAlarmsOnLaterReArmsTheDeniedReminderExact() =
        runBlocking {
            ShadowAlarmManager.setCanScheduleExactAlarms(false)
            val c = chat()
            c.remind()
            c.onPermissionResult(granted = false)
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
            RescheduleReceiver().onReceive(app, Intent(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED))
            assertEquals(2, alarms().size)
            assertEquals(1, alarms().count { it.isExact() })
        }
}
