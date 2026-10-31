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

/** K8 on Robolectric: the keyboard probe window, and Maya moving out of the keyboard's way and back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34], qualifiers = "w411dp-h891dp-xxhdpi")
class OverlayImeServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var controller: ServiceController<OverlayService>? = null

    private fun start(): OverlayService {
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        shadowOf(Looper.getMainLooper()).idle()
        return c.get()
    }

    private fun views() = Shadow.extract<ShadowWindowManagerImpl>(app.getSystemService(WindowManager::class.java)).views

    private fun maya() = views().first { !isImeProbe(it) }.layoutParams as WindowManager.LayoutParams

    private fun keyboard(
        s: OverlayService,
        state: ImeState,
    ) {
        s.onProbeImeForTest(state)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Before fun allowReceivers() = allowNotExportedReceivers(app)

    @Before fun pinDaytime() = pinAvatarClock(10)

    @Before fun freshDiagnostics() = OverlayImeDiagnostics.resetForTest()

    @After fun tearDown() {
        unpinAvatarClock()
        runCatching { controller?.destroy() }
        OverlayHooks.reportVisible(false)
    }

    @Test fun theProbeIsAnInvisibleUntouchableWindowBehindTheKeyboard() {
        val s = start()
        assertTrue(s.imeProbeAddedForTest)
        assertEquals("the debug line's holder records it", ImeProbeState.Status.ADDED, OverlayImeDiagnostics.state.status)
        val probe = views().single { isImeProbe(it) }
        val lp = probe.layoutParams as WindowManager.LayoutParams
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, lp.type)
        assertTrue(lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertTrue(lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        assertEquals(0f, lp.alpha, 0f)
        assertEquals(1, lp.width)
        assertEquals(WindowManager.LayoutParams.MATCH_PARENT, lp.height)
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            lp.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
        )
    }

    @Test fun sheMovesAboveTheKeyboardAndBackToTheSameSpot() {
        val s = start()
        val b = s.machineForTest.bounds
        val downY = maya().y
        val x = maya().x
        val ime = ImeState(visible = true, bottomPx = b.screenH / 3)
        keyboard(s, ime)
        assertEquals(ime, s.imeForTest)
        assertEquals(b.screenH - b.screenH / 3, s.machineForTest.bounds.floorY)
        assertEquals("up by exactly the floor change", downY - (b.floorY - (b.screenH - b.screenH / 3)), maya().y)
        assertEquals("only up, not sideways", x, maya().x)
        keyboard(s, ImeState.HIDDEN)
        assertEquals("exactly where she was", downY, maya().y)
        assertEquals(x, maya().x)
    }

    @Test fun hidingHerTakesTheProbeAwayAndForgetsTheKeyboard() {
        val s = start()
        keyboard(s, ImeState(visible = true, bottomPx = 800))
        s.onStartCommand(Intent(app, OverlayService::class.java).setAction(OverlayService.ACTION_HIDE), 0, 1)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(s.imeProbeAddedForTest)
        assertTrue(views().none { isImeProbe(it) })
        assertEquals(ImeState.HIDDEN, s.imeForTest)
        assertEquals(ImeProbeState.Status.REMOVED, OverlayImeDiagnostics.state.status)
    }
}
