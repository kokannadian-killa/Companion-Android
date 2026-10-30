package com.kokannadian.companion.app.overlay.voice

import android.app.Notification
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.voice.android.PushToTalkService
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The microphone foreground service: foreground with a visible notification while running, and a working Stop. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PushToTalkServiceTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun startGoesForegroundWithListeningNotification() {
        val controller = Robolectric.buildService(PushToTalkService::class.java, PushToTalkService.intent(context)).create()
        controller.startCommand(0, 1)
        assertEquals(PushToTalkService.Status.RUNNING, PushToTalkService.status.value)
        val n = shadowOf(controller.get()).lastForegroundNotification
        assertEquals(PushToTalkService.LISTENING_TITLE, n.extras.getString(Notification.EXTRA_TITLE))
        assertTrue("has a Stop action", n.actions.any { it.title == PushToTalkService.STOP_LABEL })
        assertEquals(PushToTalkService.NOTIFICATION_ID, shadowOf(controller.get()).lastForegroundNotificationId)

        controller.destroy()
        assertEquals(PushToTalkService.Status.STOPPED, PushToTalkService.status.value)
    }

    @Test fun stopActionAsksTheSessionToCancelAndStops() =
        runTest(UnconfinedTestDispatcher()) {
            val stop = async(start = CoroutineStart.UNDISPATCHED) { PushToTalkService.stopRequests.first() }
            val intent = PushToTalkService.intent(context).setAction(PushToTalkService.ACTION_STOP)
            val controller = Robolectric.buildService(PushToTalkService::class.java, intent).create()
            controller.startCommand(0, 1)
            stop.await()
            assertTrue(shadowOf(controller.get()).isStoppedBySelf)
        }
}
