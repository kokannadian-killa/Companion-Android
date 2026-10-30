package com.kokannadian.companion.app.overlay

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.overlay.OverlayHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The overlay's night-time sleepy state reads [AvatarClock], so it can be pinned: 23:00-05:59 she rests in
 * SLEEPY_OVERLAY even right after input, 06:00-22:59 she doesn't; a Voice mood (TALKING) wins in the day and
 * null hands back. Before this, OverlayServiceTest read the real hour and failed from 23:00 to 06:00.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class OverlayClockTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before fun allowReceivers() = allowNotExportedReceivers(app) // API < 33: see ApiLevelCompat.kt

    private var controller: ServiceController<OverlayService>? = null

    @After fun tearDown() {
        runCatching { controller?.destroy() }
        OverlayHooks.setMood(null)
        OverlayHooks.reportVisible(false)
        unpinAvatarClock()
    }

    private fun startAt(
        hour: Int,
        minute: Int = 0,
    ): OverlayService {
        pinAvatarClock(hour, minute)
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        idle(1_000)
        return c.get()
    }

    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private fun restsAt(
        hour: Int,
        minute: Int = 0,
    ): AvatarState = startAt(hour, minute).machineForTest.state

    @Test fun nightIsSleepy() {
        assertEquals(AvatarState.SLEEPY_OVERLAY, restsAt(23, 0))
    }

    @Test fun threeAmIsSleepy() {
        assertEquals(AvatarState.SLEEPY_OVERLAY, restsAt(3, 0))
    }

    @Test fun fiveFiftyNineIsStillSleepy() {
        assertEquals(AvatarState.SLEEPY_OVERLAY, restsAt(5, 59))
    }

    @Test fun sixAmIsAwake() {
        assertNotEquals(AvatarState.SLEEPY_OVERLAY, restsAt(6, 0))
    }

    @Test fun tenFiftyNinePmIsAwake() {
        assertNotEquals(AvatarState.SLEEPY_OVERLAY, restsAt(22, 59))
    }

    @Test fun daytimeMoodIsDrawnAndNullHandsBack() {
        val s = startAt(10)
        assertNotEquals(AvatarState.SLEEPY_OVERLAY, s.machineForTest.state)
        OverlayHooks.setMood(AvatarState.TALKING)
        idle(200)
        assertEquals(AvatarState.TALKING, s.machineForTest.state)
        OverlayHooks.setMood(null)
        idle(200)
        assertNotEquals(AvatarState.TALKING, s.machineForTest.state)
        assertNotEquals(AvatarState.SLEEPY_OVERLAY, s.machineForTest.state)
    }

    @Test fun theHourFollowsAPinChangeWhileRunning() {
        val s = startAt(10)
        assertNotEquals(AvatarState.SLEEPY_OVERLAY, s.machineForTest.state)
        pinAvatarClock(23, 30) // the evening goes on: the next tick reads the new hour
        idle(1_000)
        assertEquals(AvatarState.SLEEPY_OVERLAY, s.machineForTest.state)
    }

    @Test fun anInstanceHourProviderOverridesTheSharedClock() {
        pinAvatarClock(3)
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java)
        c.get().hourOfDay = { 10 }
        c.create()
        controller = c
        idle(1_000)
        assertNotEquals(AvatarState.SLEEPY_OVERLAY, c.get().machineForTest.state)
    }

    @Test fun unpinnedIsTheRealClockInTheDefaultZone() {
        unpinAvatarClock()
        val before = LocalTime.now().hour
        val h = AvatarClock.hourOfDay()
        val after = LocalTime.now().hour
        assertTrue("hour $h vs $before/$after", h == before || h == after)
    }

    @Test fun pinnedClockUsesItsOwnZone() {
        // 14:00 UTC is 23:00 in Tokyo: the clock's zone decides, not the instant's UTC hour.
        val instant = LocalDateTime.of(2026, 10, 29, 14, 0).toInstant(ZoneOffset.UTC)
        AvatarClock.pin(Clock.fixed(instant, ZoneId.of("Asia/Tokyo")))
        assertEquals(23, AvatarClock.hourOfDay())
    }
}
