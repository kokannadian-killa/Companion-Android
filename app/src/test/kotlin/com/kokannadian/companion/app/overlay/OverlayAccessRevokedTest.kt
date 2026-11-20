package com.kokannadian.companion.app.overlay

import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.core.overlay.OverlayHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

/**
 * "Display over other apps" turned off while Maya runs: Android only hides her window, so the next addView (screen
 * back on, Show) would throw BadTokenException with the app closed. She stops quietly instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OverlayAccessRevokedTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var controller: ServiceController<OverlayService>? = null

    private fun overlayViews() =
        Shadow.extract<ShadowWindowManagerImpl>(app.getSystemService(WindowManager::class.java)).views.filterNot { isImeProbe(it) }

    @Before fun allowReceivers() = allowNotExportedReceivers(app)

    @Before fun pinDaytime() = pinAvatarClock(10)

    @After fun tearDown() {
        unpinAvatarClock()
        runCatching { controller?.destroy() }
        ShadowSettings.setCanDrawOverlays(false)
        OverlayHooks.reportVisible(false)
    }

    @Test fun screenBackOnAfterOverlayAccessWasRevokedStopsInsteadOfAddingTheWindow() {
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        shadowOf(Looper.getMainLooper()).idle()
        val s = c.get()
        assertEquals(1, overlayViews().size)

        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, overlayViews().size)

        ShadowSettings.setCanDrawOverlays(false) // the user turns it off in Settings while she's hidden
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, overlayViews().size)
        assertFalse(OverlayHooks.isOverlayVisible())
        assertTrue(shadowOf(s).isStoppedBySelf)
    }

    @Test fun showFromTheNotificationAfterRevokeStopsToo() {
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        shadowOf(Looper.getMainLooper()).idle()
        val s = c.get()
        s.onStartCommand(Intent(app, OverlayService::class.java).setAction(OverlayService.ACTION_HIDE), 0, 1)
        shadowOf(Looper.getMainLooper()).idle()

        ShadowSettings.setCanDrawOverlays(false)
        s.onStartCommand(Intent(app, OverlayService::class.java).setAction(OverlayService.ACTION_SHOW), 0, 2)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, overlayViews().size)
        assertFalse(OverlayHooks.isOverlayVisible())
        assertTrue(shadowOf(s).isStoppedBySelf)
    }
}
