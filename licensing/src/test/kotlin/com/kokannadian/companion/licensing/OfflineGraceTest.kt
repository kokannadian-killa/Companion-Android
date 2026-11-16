package com.kokannadian.companion.licensing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

/** [TrialAccounting] rules for the cached unlock's offline grace window ([OfflineGrace]). */
class OfflineGraceTest {
    private val day = Duration.ofDays(1).toMillis()
    private val limits = TrialLimits(duration = Duration.ofDays(3), messages = 50)
    private val grace = Duration.ofDays(OfflineGrace.OFFLINE_GRACE_DAYS)
    private val clock = FakeTrialClock()
    private var state = TrialState()

    private fun tick() {
        state = TrialAccounting.advance(state, clock.sample())
    }

    private fun entitlement() = TrialAccounting.evaluate(state, limits, grace)

    private fun verifiedNow() {
        tick()
        state = TrialAccounting.setUnlocked(state, true)
    }

    @Test fun `the default window is the documented constant and longer than the trial`() {
        assertEquals(Duration.ofDays(OfflineGrace.OFFLINE_GRACE_DAYS), OfflineGrace.DEFAULT)
        assertTrue(OfflineGrace.DEFAULT > limits.duration)
    }

    @Test fun `a confirmation stamps the trusted time, and revoking clears it`() {
        tick()
        clock.pass(2 * day)
        verifiedNow()
        assertEquals(state.consumedMillis, state.unlockVerifiedAtMillis)
        state = TrialAccounting.setUnlocked(state, false)
        assertFalse(state.unlocked)
        assertNull(state.unlockVerifiedAtMillis)
    }

    @Test fun `unlocked right up to the end of the window`() {
        verifiedNow()
        clock.pass(grace.toMillis())
        tick()
        assertEquals(Entitlement.Unlocked, entitlement())
    }

    @Test fun `after the window the trial rules apply again`() {
        verifiedNow()
        clock.pass(grace.toMillis() + 1)
        tick()
        assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), entitlement())
        assertTrue("the purchase stays cached for the next store check", state.unlocked)
    }

    @Test fun `a new confirmation restarts the window`() {
        verifiedNow()
        clock.pass(grace.toMillis() - day)
        verifiedNow()
        clock.pass(grace.toMillis() - day)
        tick()
        assertEquals(Entitlement.Unlocked, entitlement())
    }

    @Test fun `time with the phone off counts toward the window`() {
        verifiedNow()
        clock.reboot(offMillis = grace.toMillis() + day)
        tick()
        assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), entitlement())
    }

    @Test fun `setting the clock back can't stretch the window`() {
        verifiedNow()
        clock.pass(grace.toMillis() + day)
        tick()
        clock.wall -= 30 * day // rolled back while on
        tick()
        clock.reboot(offMillis = 0) // and after a reboot
        clock.wall -= 30 * day
        tick()
        assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), entitlement())
    }

    @Test fun `an unlock stored before the grace stamp existed reads as confirmed at time zero`() {
        tick()
        state = state.copy(unlocked = true, unlockVerifiedAtMillis = null)
        assertEquals(Entitlement.Unlocked, entitlement())
        clock.pass(grace.toMillis() + 1)
        tick()
        assertFalse(TrialAccounting.unlockValid(state, grace))
    }
}
