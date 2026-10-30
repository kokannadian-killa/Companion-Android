package com.kokannadian.companion.app.overlay

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * [OverlayLauncher] on Android 13, 14 and 15: a direct start from the visible overlay, and the "Tap to open"
 * fallback (notification, or a tappable bubble with notifications off) when the start throws or is blocked silently.
 * Never a full-screen intent.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 34, 35])
class OverlayLauncherTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    private val owner =
        object : LifecycleOwner {
            override val lifecycle: Lifecycle get() = registry
        }
    private val registry: LifecycleRegistry = LifecycleRegistry.createUnsafe(owner).apply { currentState = Lifecycle.State.CREATED }

    private val started = mutableListOf<Intent>()
    private val bubbles = mutableListOf<Pair<String, () -> Unit>>()
    private var bubbleShows = true
    private var throwOnStart: RuntimeException? = null
    private var canDraw = true

    private fun launcher() =
        OverlayLauncher(
            app,
            bubble = { text, onTap ->
                if (bubbleShows) bubbles += text to onTap
                bubbleShows
            },
            start = {
                throwOnStart?.let { e -> throw e }
                started += it
            },
            lifecycle = { registry },
            canDrawOverlays = { canDraw },
        )

    private val chat get() = OverlayService.openChatIntent(app)

    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private fun posted(): List<Notification> = shadowOf(nm).allNotifications.filter { it.channelId == OverlayLauncher.CHANNEL_ID }

    private val sdk = Build.VERSION.SDK_INT

    @Before fun notificationsOn() {
        shadowOf(nm).setNotificationsEnabled(true)
    }

    @Test fun startsDirectlyFromTheVisibleOverlayAndNothingElseWhenTheAppOpens() {
        val l = launcher()
        assertEquals(OverlayLauncher.Outcome.STARTED, l.launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true))
        assertEquals(MainActivity::class.java.name, started.single().component!!.className)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START) // MainActivity came up
        idle(OverlayLauncher.WATCHDOG_MS + 500)
        assertTrue(posted().isEmpty())
        assertNull(l.lastFallback)
    }

    @Test fun alreadyInFrontNeedsNoWatchdog() {
        registry.currentState = Lifecycle.State.RESUMED
        assertEquals(OverlayLauncher.Outcome.STARTED, launcher().launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true))
        idle(OverlayLauncher.WATCHDOG_MS + 500)
        assertTrue(posted().isEmpty())
    }

    @Test fun aSilentlyBlockedStartPostsTapToOpenAfterTheWatchdog() {
        val l = launcher()
        l.launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true)
        idle(OverlayLauncher.WATCHDOG_MS - 100)
        assertTrue("not before the watchdog", posted().isEmpty())
        idle(200)
        val n = posted().single()
        assertEquals("Tap to open the chat", shadowOf(n).contentTitle)
        assertEquals(OverlayLauncher.Outcome.NOTIFICATION, l.lastFallback)
        assertTapOpens(n, MainActivity::class.java.name)
    }

    @Test fun aThrowingStartFallsBackAtOnce() {
        throwOnStart = SecurityException("Background activity launch blocked")
        val l = launcher()
        assertEquals(OverlayLauncher.Outcome.NOTIFICATION, l.launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true))
        assertTapOpens(posted().single(), MainActivity::class.java.name)
    }

    @Test fun activityNotFoundAlsoFallsBack() {
        throwOnStart = android.content.ActivityNotFoundException("gone")
        assertEquals(OverlayLauncher.Outcome.NOTIFICATION, launcher().launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true))
    }

    @Test fun pushToTalkFallbackSaysVoiceAndOpensThePushToTalkScreen() {
        throwOnStart = SecurityException("blocked")
        val voice = OverlayService.pushToTalkIntent(app)
        launcher().launch(voice, OverlayLauncher.Target.VOICE, overlayVisible = true)
        val n = posted().single()
        assertEquals("Tap to open voice chat", shadowOf(n).contentTitle)
        val target = shadowOf(n.contentIntent).savedIntent
        assertEquals(voice.action, target.action)
        assertEquals(app.packageName, target.`package`)
    }

    @Test fun hiddenOverlayOn15GoesStraightToTheFallbackButStartsBelow15() {
        val out = launcher().launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = false)
        if (sdk >= 35) {
            assertTrue("no BAL exemption without a visible overlay window on 15", started.isEmpty())
            assertEquals(OverlayLauncher.Outcome.NOTIFICATION, out)
        } else {
            assertEquals(1, started.size) // SYSTEM_ALERT_WINDOW exempts it on 13/14
            assertEquals(OverlayLauncher.Outcome.STARTED, out)
        }
    }

    @Test fun withoutTheOverlayPermissionItDoesNotTryToStart() {
        canDraw = false
        assertEquals(OverlayLauncher.Outcome.NOTIFICATION, launcher().launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true))
        assertTrue(started.isEmpty())
    }

    @Test fun notificationsOffShowsATappableBubbleThatRetriesTheStart() {
        shadowOf(nm).setNotificationsEnabled(false)
        throwOnStart = SecurityException("blocked")
        val l = launcher()
        assertEquals(OverlayLauncher.Outcome.BUBBLE, l.launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true))
        assertTrue(posted().isEmpty())
        val (text, onTap) = bubbles.single()
        assertEquals("Tap to open", text)
        throwOnStart = null // the tap on her window is a fresh user action
        onTap()
        assertEquals(MainActivity::class.java.name, started.single().component!!.className)
    }

    @Test fun nowhereToSaySoIsNoneAndDoesNotCrash() {
        shadowOf(nm).setNotificationsEnabled(false)
        bubbleShows = false
        throwOnStart = SecurityException("blocked")
        assertEquals(OverlayLauncher.Outcome.NONE, launcher().launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true))
    }

    @Test fun theAppComingUpCancelsAStaleTapToOpen() {
        throwOnStart = SecurityException("blocked")
        launcher().launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true)
        assertEquals(1, posted().size)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START) // the user opened the app another way
        assertTrue(posted().isEmpty())
    }

    @Test fun aNewLaunchReplacesTheOldWatchdog() {
        val l = launcher()
        l.launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true)
        idle(OverlayLauncher.WATCHDOG_MS - 500)
        l.launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true)
        idle(OverlayLauncher.WATCHDOG_MS - 500)
        assertTrue("the first watchdog was dropped", posted().isEmpty())
        idle(600)
        assertEquals(1, posted().size)
    }

    @Test fun releaseDropsThePendingWatchdog() {
        val l = launcher()
        l.launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true)
        l.release()
        idle(OverlayLauncher.WATCHDOG_MS + 500)
        assertTrue(posted().isEmpty())
    }

    @Test fun fallbackChannelIsHeadsUpButTheNotificationHasNoFullScreenIntent() {
        throwOnStart = SecurityException("blocked")
        launcher().launch(chat, OverlayLauncher.Target.CHAT, overlayVisible = true)
        val ch = nm.getNotificationChannel(OverlayLauncher.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, ch.importance)
        val n = posted().single()
        assertNull("never a full-screen intent", n.fullScreenIntent)
        assertTrue(n.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertEquals(OverlayLauncher.NOTIFICATION_TIMEOUT_MS, n.timeoutAfter)
    }

    @Test fun creatorOptInOnlyOn15AndUp() {
        val opts = OverlayLauncher.creatorOptions(sdk)
        if (sdk >= 35) assertNotNull(opts) else assertNull(opts)
        assertNull(OverlayLauncher.creatorOptions(34))
    }

    private fun assertTapOpens(
        n: Notification,
        activity: String,
    ) {
        assertNull(n.fullScreenIntent)
        val pi = shadowOf(n.contentIntent)
        assertTrue("the tap opens an activity", pi.isActivityIntent)
        assertTrue("immutable", pi.isImmutable)
        assertEquals(activity, pi.savedIntent.component!!.className)
        assertTrue(pi.savedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertFalse(pi.isBroadcastIntent)
    }
}
