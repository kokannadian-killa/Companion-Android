package com.kokannadian.companion.app.overlay

import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/** Toggle persistence and canDrawOverlays gating (OverlayController + OverlayPrefs). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class OverlayControllerTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var canDraw = false
    private val starter =
        object : OverlayServiceStarter {
            var starts = 0
            var stops = 0

            override fun start() {
                starts++
            }

            override fun stop() {
                stops++
            }
        }

    private fun controller() = OverlayController(app, OverlayPrefs(app), canDraw = { canDraw }, service = starter)

    @Before fun clear() {
        app
            .getSharedPreferences(OverlayPrefs.NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test fun offByDefault() {
        assertFalse(OverlayPrefs(app).enabled)
        canDraw = true
        assertFalse(controller().isOn())
        controller().onAppOpened()
        assertEquals(0, starter.starts)
    }

    @Test fun turningOnWithPermissionStartsAndPersists() {
        canDraw = true
        assertEquals(OverlayController.Result.Started, controller().setEnabled(true))
        assertEquals(1, starter.starts)
        assertTrue(OverlayPrefs(app).enabled) // a fresh prefs instance reads it back
        assertTrue(controller().isOn())
    }

    @Test fun turningOnWithoutPermissionOpensTheOverlaySettingsPageForThisPackage() {
        val r = controller().setEnabled(true)
        assertTrue(r is OverlayController.Result.NeedsPermission)
        val intent = (r as OverlayController.Result.NeedsPermission).intent
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, intent.action)
        assertEquals("package:${app.packageName}", intent.dataString)
        assertFalse(OverlayPrefs(app).enabled)
        assertEquals(0, starter.starts)
    }

    @Test fun resumeAfterGrantFinishesTurningOn() {
        controller().setEnabled(true)
        canDraw = true
        assertTrue(controller().onResume()) // a new controller (recreated screen) still finishes it
        assertEquals(1, starter.starts)
        assertTrue(OverlayPrefs(app).enabled)
    }

    @Test fun resumeWithoutGrantStaysOff() {
        controller().setEnabled(true)
        assertFalse(controller().onResume())
        assertFalse(OverlayPrefs(app).enabled)
        canDraw = true
        assertFalse(controller().onResume()) // the pending turn-on was dropped: granting later needs a new tap
        assertEquals(0, starter.starts)
    }

    @Test fun revokedPermissionDropsTheToggleOnResume() {
        canDraw = true
        controller().setEnabled(true)
        canDraw = false
        assertFalse(controller().onResume())
        assertFalse(OverlayPrefs(app).enabled)
        assertEquals(1, starter.stops)
    }

    @Test fun turningOffStopsAndPersists() {
        canDraw = true
        controller().setEnabled(true)
        assertEquals(OverlayController.Result.Stopped, controller().setEnabled(false))
        assertEquals(1, starter.stops)
        assertFalse(OverlayPrefs(app).enabled)
    }

    @Test fun appOpenStartsOnlyWhenEnabledAndAllowed() {
        canDraw = true
        controller().setEnabled(true)
        controller().onAppOpened()
        assertEquals(2, starter.starts)
        canDraw = false
        controller().onAppOpened()
        assertEquals(2, starter.starts)
        assertFalse(OverlayPrefs(app).enabled)
    }

    @Test fun defaultCheckerReadsSettingsCanDrawOverlays() {
        val real = OverlayController(app, OverlayPrefs(app), service = starter)
        ShadowSettings.setCanDrawOverlays(false)
        assertTrue(real.setEnabled(true) is OverlayController.Result.NeedsPermission)
        ShadowSettings.setCanDrawOverlays(true)
        assertTrue(real.onResume())
        assertEquals(1, starter.starts)
    }
}
