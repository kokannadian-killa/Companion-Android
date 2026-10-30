package com.kokannadian.companion.licensing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class TrialAccountingTest {
    private val hour = Duration.ofHours(1).toMillis()
    private val day = Duration.ofDays(1).toMillis()
    private val limits = TrialLimits(duration = Duration.ofDays(3), messages = 50)
    private val clock = FakeTrialClock()
    private var state = TrialState()

    private fun tick() {
        state = TrialAccounting.advance(state, clock.sample())
    }

    private fun messages(n: Int) = repeat(n) { state = TrialAccounting.recordMessage(state) }

    private fun entitlement() = TrialAccounting.evaluate(state, limits)

    @Test
    fun `fresh trial has full allowance`() {
        tick()
        val e = entitlement() as Entitlement.Trial
        assertEquals(Duration.ofDays(3), e.timeRemaining)
        assertEquals(50, e.messagesRemaining)
        assertEquals(3, e.daysRemaining)
    }

    @Test
    fun `days remaining rounds up`() {
        assertEquals(2, Entitlement.Trial(Duration.ofHours(25), 1).daysRemaining)
        assertEquals(1, Entitlement.Trial(Duration.ofMillis(1), 1).daysRemaining)
        assertEquals(0, Entitlement.Trial(Duration.ZERO, 1).daysRemaining)
    }

    @Test
    fun `trial expires by days`() {
        tick()
        clock.pass(3 * day - 1)
        tick()
        assertTrue(entitlement() is Entitlement.Trial)
        clock.pass(1)
        tick()
        assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), entitlement())
    }

    @Test
    fun `trial expires by messages`() {
        tick()
        messages(49)
        assertEquals(1, (entitlement() as Entitlement.Trial).messagesRemaining)
        messages(1)
        assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), entitlement())
    }

    @Test
    fun `whichever limit comes first ends the trial`() {
        // Messages first: day 1, all 50 used.
        tick()
        clock.pass(day)
        tick()
        messages(50)
        assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), entitlement())

        // Time first: 3 days pass with only 10 messages.
        state = TrialState()
        tick()
        messages(10)
        clock.pass(3 * day)
        tick()
        assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), entitlement())
    }

    @Test
    fun `time counts across reboots including time switched off`() {
        tick()
        clock.pass(day)
        tick()
        clock.reboot(offMillis = day)
        tick()
        assertEquals(Duration.ofDays(1), (entitlement() as Entitlement.Trial).timeRemaining)
    }

    @Test
    fun `rolling the clock back while running does not extend the trial`() {
        tick()
        clock.pass(2 * day)
        tick()
        clock.wall -= 10 * day // user sets the date back
        clock.pass(day)
        tick()
        assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), entitlement())
    }

    @Test
    fun `rolling the clock back and rebooting never gives time back`() {
        tick()
        clock.pass(2 * day)
        tick()
        val usedBefore = state.consumedMillis
        clock.reboot(offMillis = 0)
        clock.wall -= 30 * day
        tick()
        assertEquals(usedBefore, state.consumedMillis)
        assertTrue(state.maxWallSeenMillis > clock.wall)
        // Keeps counting monotonic time in the rolled-back session.
        clock.pass(day)
        tick()
        assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), entitlement())
    }

    @Test
    fun `wall time after a reboot is measured from the maximum seen`() {
        tick()
        clock.pass(day)
        tick()
        clock.wall -= 5 * hour // rolled back 5 h ...
        tick()
        clock.reboot(offMillis = 6 * hour) // ... then off 6 h: only 1 h is beyond the max seen
        tick()
        assertEquals(day + hour, state.consumedMillis)
    }

    @Test
    fun `unknown boot count falls back to elapsed going down`() {
        clock.boot = null
        tick()
        clock.pass(hour)
        tick()
        clock.reboot(offMillis = 2 * hour)
        tick()
        assertEquals(3 * hour, state.consumedMillis)
    }

    @Test
    fun `unlocked overrides an expired trial`() {
        tick()
        messages(50)
        clock.pass(10 * day)
        tick()
        state = state.copy(unlocked = true)
        assertEquals(Entitlement.Unlocked, entitlement())
    }
}
