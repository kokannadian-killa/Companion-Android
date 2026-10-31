package com.kokannadian.companion.app.overlay

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.core.overlay.OverlayHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
import java.time.Duration

/**
 * OverlayService's own launches (single tap -> chat, long press -> push-to-talk) on Android 13, 14 and 15 go through
 * [OverlayLauncher]: they start directly from her visible window and fall back to "Tap to open" when blocked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 33, 34, 35])
class OverlayLaunchServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val nm get() = app.getSystemService(NotificationManager::class.java)
    private var controller: ServiceController<OverlayService>? = null

    private val owner =
        object : LifecycleOwner {
            override val lifecycle: Lifecycle get() = registry
        }
    private val registry: LifecycleRegistry = LifecycleRegistry.createUnsafe(owner).apply { currentState = Lifecycle.State.CREATED }

    @Before fun allowReceivers() = allowNotExportedReceivers(app) // API < 33: see ApiLevelCompat.kt

    @Before fun setUp() {
        pinAvatarClock(10)
        shadowOf(nm).setNotificationsEnabled(true)
    }

    @After fun tearDown() {
        unpinAvatarClock()
        runCatching { controller?.destroy() }
        OverlayHooks.voice = null
        OverlayHooks.reportVisible(false)
    }

    private fun start(): OverlayService {
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        idle(0)
        shadowOf(app).clearNextStartedActivities()
        return c.get()
    }

    private fun idle(ms: Long) {
        val l = shadowOf(Looper.getMainLooper())
        if (ms == 0L) l.idle() else l.idleFor(Duration.ofMillis(ms))
    }

    private fun tap(s: OverlayService) {
        s.routerForTest.dispatch(OverlayGesture.SingleTap)
        idle(400) // OPEN_CHAT_DELAY_MS: the hop starts first
    }

    private fun posted(): List<Notification> = shadowOf(nm).allNotifications.filter { it.channelId == OverlayLauncher.CHANNEL_ID }

    private fun nextStarted(s: OverlayService): Intent? = shadowOf(s).nextStartedActivity ?: shadowOf(app).nextStartedActivity

    @Test fun tapOpensTheChatDirectlyAndNoFallbackOnceItIsUp() {
        val s = start()
        s.replaceLauncherForTest(lifecycle = { registry })
        tap(s)
        assertEquals(MainActivity::class.java.name, nextStarted(s)!!.component!!.className)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        idle(OverlayLauncher.WATCHDOG_MS + 500)
        assertTrue(posted().isEmpty())
    }

    @Test fun silentlyBlockedChatStartPostsTapToOpen() {
        val s = start()
        s.replaceLauncherForTest(lifecycle = { registry })
        tap(s)
        idle(OverlayLauncher.WATCHDOG_MS + 500)
        val n = posted().single()
        assertEquals("Tap to open the chat", shadowOf(n).contentTitle)
        assertNull(n.fullScreenIntent)
        assertEquals(MainActivity::class.java.name, shadowOf(n.contentIntent).savedIntent.component!!.className)
    }

    @Test fun throwingChatStartFallsBackAndDoesNotCrashTheService() {
        val s = start()
        s.replaceLauncherForTest(start = { throw SecurityException("Background activity launch blocked") }, lifecycle = { registry })
        tap(s)
        assertEquals(1, posted().size)
        assertNull(posted().single().fullScreenIntent)
    }

    @Test fun blockedPushToTalkPostsTapToOpenVoiceChat() {
        val s = start()
        s.replaceLauncherForTest(start = { throw SecurityException("blocked") }, lifecycle = { registry })
        s.routerForTest.dispatch(OverlayGesture.LongPressStart)
        idle(0)
        s.routerForTest.dispatch(OverlayGesture.LongPressEnd)
        val n = posted().single()
        assertEquals("Tap to open voice chat", shadowOf(n).contentTitle)
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, shadowOf(n.contentIntent).savedIntent.action)
    }

    @Test fun pushToTalkStartsDirectlyWhenAllowed() {
        val s = start()
        s.replaceLauncherForTest(lifecycle = { registry })
        s.routerForTest.dispatch(OverlayGesture.LongPressStart)
        idle(0)
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, nextStarted(s)!!.action)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        s.routerForTest.dispatch(OverlayGesture.LongPressEnd)
        idle(OverlayLauncher.WATCHDOG_MS + 500)
        assertTrue(posted().isEmpty())
    }

    @Test fun withNotificationsOffATappableBubbleRetriesFromHerWindow() {
        shadowOf(nm).setNotificationsEnabled(false)
        val s = start()
        var fail = true
        s.replaceLauncherForTest(
            start = { if (fail) throw SecurityException("blocked") else s.startActivity(it) },
            lifecycle = { registry },
        )
        tap(s)
        idle(0)
        assertEquals("Tap to open", s.lastBubbleTextForTest)
        assertTrue(posted().isEmpty())
        val wm = Shadow.extract<ShadowWindowManagerImpl>(app.getSystemService(WindowManager::class.java))
        val bubble = wm.views.filterIsInstance<android.widget.TextView>().single { it.text == "Tap to open" }
        assertTrue(
            "touchable",
            (bubble.layoutParams as WindowManager.LayoutParams).flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE == 0,
        )
        fail = false
        bubble.performClick()
        idle(0)
        assertEquals(MainActivity::class.java.name, nextStarted(s)!!.component!!.className)
        assertTrue(
            "bubble gone after the tap",
            wm.views.none {
                it is android.widget.TextView &&
                    (it as android.widget.TextView).text == "Tap to open"
            },
        )
    }
}
