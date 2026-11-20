package com.kokannadian.companion.app.overlay

import android.app.Application
import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.os.Looper
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.core.overlay.OverlayHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

/**
 * The chat session can't be built when the overlay service starts: it has already kept Android's startForeground()
 * promise, then stops cleanly (foreground removed, stopSelf) and its later callbacks don't touch the missing session.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class OverlaySessionFailureTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** The foreground notification at the moment the service asked for the chat session (null = not yet foreground). */
    private var foregroundWhenSessionAsked: Notification? = null

    private fun overlayViews() =
        Shadow.extract<ShadowWindowManagerImpl>(app.getSystemService(WindowManager::class.java)).views.filterNot { isImeProbe(it) }

    @Before fun setUp() {
        allowNotExportedReceivers(app)
        pinAvatarClock(10)
        ShadowSettings.setCanDrawOverlays(true)
        OverlayService.sessionFor = {
            foregroundWhenSessionAsked = shadowOf(it as Service).lastForegroundNotification
            throw IllegalStateException("chat session unavailable")
        }
    }

    @After fun tearDown() {
        OverlayService.sessionFor = { ChatSession.get(it) }
        unpinAvatarClock()
        ShadowSettings.setCanDrawOverlays(false)
        OverlayHooks.reportVisible(false)
    }

    @Test fun failingChatSessionStartsForegroundFirstThenStopsCleanly() {
        val c = Robolectric.buildService(OverlayService::class.java).create() // threw out of onCreate before
        shadowOf(Looper.getMainLooper()).idle()
        val s = c.get()
        val sh = shadowOf(s)

        assertNotNull("startForeground() came before the chat session", foregroundWhenSessionAsked)
        assertTrue(sh.isForegroundStopped)
        assertTrue("its notification is removed", sh.notificationShouldRemoved)
        assertTrue(sh.isStoppedBySelf)
        assertEquals(0, overlayViews().size)
        assertFalse(OverlayHooks.isOverlayVisible())
    }

    @Test fun laterCallbacksOnTheHalfStartedServiceDoNotCrash() {
        val c = Robolectric.buildService(OverlayService::class.java).create()
        val s = c.get()
        listOf(OverlayService.ACTION_SHOW, OverlayService.ACTION_HIDE, null).forEachIndexed { i, action ->
            s.onStartCommand(Intent(app, OverlayService::class.java).setAction(action), 0, i + 1)
        }
        s.onConfigurationChanged(Configuration(app.resources.configuration))
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON)) // its receivers were never registered
        shadowOf(Looper.getMainLooper()).idle()
        c.destroy()
        assertEquals(0, overlayViews().size)
    }
}
