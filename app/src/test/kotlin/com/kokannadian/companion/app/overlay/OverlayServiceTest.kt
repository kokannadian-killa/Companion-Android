package com.kokannadian.companion.app.overlay

import android.app.Application
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Looper
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.overlay.OverlayVoiceHook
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
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

/** OverlayService start/stop, notification, visibility, bubble and onCancel-on-hide on Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class OverlayServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var controller: ServiceController<OverlayService>? = null

    private class FakeVoice : OverlayVoiceHook {
        val calls = mutableListOf<String>()

        override fun onLongPressStart(anchor: OverlayAnchor) {
            calls += "start"
        }

        override fun onLongPressEnd() {
            calls += "end"
        }

        override fun onCancel() {
            calls += "cancel"
        }
    }

    private fun start(): OverlayService {
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        shadowOf(Looper.getMainLooper()).idle()
        return c.get()
    }

    private fun command(
        s: OverlayService,
        action: String,
    ): Int {
        val r = s.onStartCommand(Intent(app, OverlayService::class.java).setAction(action), 0, 1)
        shadowOf(Looper.getMainLooper()).idle()
        return r
    }

    /** Maya and her bubble/menu windows; the invisible K8 keyboard probe is left out (OverlayImeServiceTest covers it). */
    private fun overlayViews() =
        Shadow.extract<ShadowWindowManagerImpl>(app.getSystemService(WindowManager::class.java)).views.filterNot { isImeProbe(it) }

    @Before fun allowReceivers() = allowNotExportedReceivers(app) // API < 33: see ApiLevelCompat.kt

    // Daytime: at 23:00-06:00 she'd rest in SLEEPY_OVERLAY (OverlayClockTest covers the night window).
    @Before fun pinDaytime() = pinAvatarClock(10)

    @After fun tearDown() {
        unpinAvatarClock()
        runCatching { controller?.destroy() }
        OverlayHooks.voice = null
        OverlayHooks.setMood(null)
        OverlayHooks.reportVisible(false)
    }

    @Test fun startsInForegroundWithALowImportanceNotificationAndIsNotSticky() {
        val s = start()
        val n = shadowOf(s).lastForegroundNotification
        assertNotNull(n)
        assertEquals(OverlayService.CHANNEL_ID, n!!.channelId)
        assertEquals(2, n.actions.size) // Hide/Show + Stop
        val ch = app.getSystemService(NotificationManager::class.java).getNotificationChannel(OverlayService.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_LOW, ch.importance)
        assertEquals(Service.START_NOT_STICKY, s.onStartCommand(Intent(app, OverlayService::class.java), 0, 1))
        n.actions.forEach { assertTrue(it.actionIntent.createdImmutable) }
    }

    @Test fun mayaIsShownAndReportedVisible() {
        start()
        assertTrue(OverlayHooks.isOverlayVisible())
        assertEquals(1, overlayViews().size)
        val lp = overlayViews().first().layoutParams as WindowManager.LayoutParams
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, lp.type)
        assertTrue(lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertTrue(overlayViews().first().filterTouchesWhenObscured)
    }

    @Test fun withoutOverlayPermissionItStopsItself() {
        ShadowSettings.setCanDrawOverlays(false)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        assertTrue(shadowOf(c.get()).isStoppedBySelf)
        assertFalse(OverlayHooks.isOverlayVisible())
    }

    @Test fun hideAndShowFromTheNotification() {
        val s = start()
        command(s, OverlayService.ACTION_HIDE)
        assertFalse(OverlayHooks.isOverlayVisible())
        assertEquals(0, overlayViews().size)
        command(s, OverlayService.ACTION_SHOW)
        assertTrue(OverlayHooks.isOverlayVisible())
        assertEquals(1, overlayViews().size)
    }

    @Test fun stopActionStopsTheService() {
        val s = start()
        command(s, OverlayService.ACTION_STOP)
        assertTrue(shadowOf(s).isStoppedBySelf)
    }

    @Test fun destroyRemovesWindowsAndReportsNotVisible() {
        start()
        controller!!.destroy()
        controller = null
        assertFalse(OverlayHooks.isOverlayVisible())
        assertEquals(0, overlayViews().size)
    }

    @Test fun screenOffHidesAndUserPresentShowsAgain() {
        start()
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(OverlayHooks.isOverlayVisible())
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(OverlayHooks.isOverlayVisible())
    }

    @Test fun chatInFrontPausesHer() {
        start()
        ChatForeground.onStart()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(OverlayHooks.isOverlayVisible())
        ChatForeground.onStop()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(OverlayHooks.isOverlayVisible())
    }

    @Test fun bubbleShowsThenAutoHides() {
        start()
        OverlayHooks.showBubble("Hello there", 1_000)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, overlayViews().size)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(1_100))
        assertEquals(1, overlayViews().size)
        OverlayHooks.showBubble("again", 10_000)
        OverlayHooks.hideBubble()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, overlayViews().size)
    }

    @Test fun bubbleIsANoOpWhileHidden() {
        val s = start()
        command(s, OverlayService.ACTION_HIDE)
        OverlayHooks.showBubble("nobody sees this", 1_000)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, overlayViews().size)
    }

    @Test fun hidingWhileALongPressIsActiveCallsOnCancel() {
        val s = start()
        val voice = FakeVoice()
        OverlayHooks.voice = voice
        s.routerForTest.dispatch(OverlayGesture.LongPressStart)
        command(s, OverlayService.ACTION_HIDE)
        assertEquals(listOf("start", "cancel"), voice.calls)
    }

    @Test fun stoppingWhileALongPressIsActiveCallsOnCancel() {
        val s = start()
        val voice = FakeVoice()
        OverlayHooks.voice = voice
        s.routerForTest.dispatch(OverlayGesture.LongPressStart)
        controller!!.destroy()
        controller = null
        assertEquals(listOf("start", "cancel"), voice.calls)
    }

    @Test fun setMoodIsDrawnAndNullHandsBack() {
        val s = start()
        OverlayHooks.setMood(AvatarState.TALKING)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200))
        assertEquals(AvatarState.TALKING, s.machineForTest.state)
        OverlayHooks.setMood(null)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200))
        assertFalse(s.machineForTest.state == AvatarState.TALKING)
    }
}
