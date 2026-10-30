package com.kokannadian.companion.licensing.billing

import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.EntitlementRepository
import com.kokannadian.companion.licensing.billing.FakeStoreBillingClient.Companion.purchase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

/**
 * [AcknowledgementRetrier] through [UnlockCoordinator] + [PlayBillingGateway] + [FakeStoreBillingClient], on the test
 * dispatcher's virtual clock (the retry scope is the test's background scope).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AckRetryTest {
    private class Entitlements : EntitlementRepository {
        val unlocked = MutableStateFlow(false)
        override val entitlement: Flow<Entitlement> =
            unlocked.map { if (it) Entitlement.Unlocked else Entitlement.Trial(Duration.ofDays(1), 9) }

        override suspend fun recordMessage() = Unit

        override suspend fun checkpoint() = Unit

        override suspend fun setUnlocked(unlocked: Boolean) {
            this.unlocked.value = unlocked
        }
    }

    private object Host : BillingHost

    private val store = FakeStoreBillingClient()
    private val entitlements = Entitlements()

    /** One acknowledgePurchase per try (no per-call retries), so tries and acks line up. */
    private fun TestScope.coordinator(
        policy: AckRetryPolicy = AckRetryPolicy(),
        gateway: PlayBillingGateway = PlayBillingGateway(store, FakeStoreBillingClient.PRODUCT, retryDelaysMs = emptyList()),
        scope: CoroutineScope = backgroundScope,
    ): UnlockCoordinator {
        // Already connected, so the timings below aren't shifted by the first connection's own immediate retry
        // (that path has its own tests: reconnect and first connection).
        store.isReady = true
        return UnlockCoordinator(gateway, entitlements, retryScope = scope, retryPolicy = policy)
    }

    private fun TestScope.advanceTo(ms: Long) {
        advanceTimeBy(ms - testScheduler.currentTime)
        runCurrent()
    }

    @Test fun `policy doubles from 1 s, caps at 30 s, and stays at the cap after the tight loop`() {
        val p = AckRetryPolicy()
        assertEquals(listOf(1_000L, 2_000, 4_000, 8_000, 16_000, 30_000, 30_000, 30_000), (0..7).map(p::delayFor))
        assertEquals(61_000L, p.tightWaitMs)
    }

    @Test fun `succeeds after N failures and unlocks only then`() =
        runTest {
            val c = coordinator()
            store.ackResults += List(4) { StoreCode.ERROR } // the purchase's own try + 3 loop tries
            assertEquals(PurchaseResult.Pending, c.purchase(Host))
            assertFalse(entitlements.unlocked.value)
            assertEquals(setOf("token-1"), c.retrier!!.activeTokens)

            advanceTo(14_999) // tries at 1 s, 3 s and 7 s fail
            assertEquals(3, c.retrier!!.attempts)
            assertFalse(entitlements.unlocked.value) // never unlocked while unacknowledged
            assertTrue(store.acknowledged.isEmpty())

            advanceTo(15_000) // 4th loop try (1+2+4+8 s) succeeds
            assertEquals(listOf("token-1"), store.acknowledged)
            assertTrue(entitlements.unlocked.value)
            assertTrue(c.retrier!!.activeTokens.isEmpty())
            assertEquals(5, store.ackCalls)
        }

    @Test fun `after the tight loop it keeps trying at the cap`() =
        runTest {
            val c = coordinator()
            store.ackResults += List(100) { StoreCode.SERVICE_UNAVAILABLE }
            c.purchase(Host)

            advanceTo(61_000) // tight loop: tries at 1, 3, 7, 15, 31 and 61 s
            assertEquals(6, c.retrier!!.attempts)
            advanceTo(90_999)
            assertEquals(6, c.retrier!!.attempts)
            advanceTo(91_000) // then every 30 s
            assertEquals(7, c.retrier!!.attempts)
            advanceTo(121_000)
            assertEquals(8, c.retrier!!.attempts)
            advanceTo(10 * 60_000L)
            assertEquals(6 + (10 * 60_000 - 61_000) / 30_000, c.retrier!!.attempts)
            assertEquals(setOf("token-1"), c.retrier!!.activeTokens) // still running
            assertFalse(entitlements.unlocked.value)

            store.ackResults.clear() // the store recovers
            advanceTo(10 * 60_000L + 30_000)
            assertTrue(entitlements.unlocked.value)
            assertTrue(c.retrier!!.activeTokens.isEmpty())
        }

    @Test fun `with the default gateway retries the tight loop ends well inside the 3-minute tester window`() =
        runTest {
            val c = coordinator(gateway = PlayBillingGateway(store, FakeStoreBillingClient.PRODUCT)) // 1 s + 3 s per call
            store.ackResults += List(1_000) { StoreCode.ERROR }
            c.purchase(Host)
            advanceTo(90_000)
            assertEquals(6, c.retrier!!.attempts) // all 6 tight tries done...
            assertEquals(3 * 7, store.ackCalls) // ...each with its 3 calls, 7 tries in all including the purchase
            assertTrue(testScheduler.currentTime < 180_000)
        }

    @Test fun `a reconnect retries at once, waking the running loop instead of starting another`() =
        runTest {
            val c = coordinator(AckRetryPolicy(initialDelayMs = 60_000, maxDelayMs = 60_000))
            store.ackResults += StoreCode.NETWORK_ERROR
            c.purchase(Host)
            advanceTo(5_000)
            assertFalse(entitlements.unlocked.value)

            store.reconnect() // onBillingSetupFinished(OK) after a disconnect
            runCurrent()
            assertEquals(listOf("token-1"), store.acknowledged)
            assertTrue(entitlements.unlocked.value)
            assertEquals(1, c.retrier!!.attempts) // the woken loop, not a second one
            assertTrue(c.retrier!!.activeTokens.isEmpty())
        }

    @Test fun `the first connection acknowledges a purchase left unacknowledged by an earlier run`() =
        runTest {
            coordinator()
            store.isReady = false
            store.owned += purchase(acknowledged = false) // paid, then the app died before acknowledging
            store.connect() // the gateway's first startConnection: onBillingSetupFinished(OK)
            runCurrent()
            assertEquals(listOf("token-1"), store.acknowledged)
            assertTrue(entitlements.unlocked.value)
        }

    @Test fun `no duplicate loops for the same token`() =
        runTest {
            val c = coordinator()
            store.ackResults += List(50) { StoreCode.ERROR }
            c.purchase(Host)
            c.restore() // fails again: same token, no new loop
            c.restore()
            assertEquals(setOf("token-1"), c.retrier!!.activeTokens)
            advanceTo(1_000)
            assertEquals(1, c.retrier!!.attempts)
            advanceTo(3_000)
            assertEquals(2, c.retrier!!.attempts)
        }

    @Test fun `stops when the purchase goes back to PENDING`() =
        runTest {
            val c = coordinator()
            store.ackResults += List(50) { StoreCode.ERROR }
            c.purchase(Host)
            store.owned.replaceAll { it.copy(state = StorePurchase.State.PENDING) }
            advanceTo(1_000)
            val calls = store.ackCalls
            assertTrue(c.retrier!!.activeTokens.isEmpty())
            advanceTo(10 * 60_000L)
            assertEquals(calls, store.ackCalls)
            assertFalse(entitlements.unlocked.value)
        }

    @Test fun `stops and locks when the purchase is refunded or revoked`() =
        runTest {
            val c = coordinator()
            store.ackResults += List(50) { StoreCode.ERROR }
            c.purchase(Host)
            entitlements.setUnlocked(true) // e.g. a stale cache
            store.owned.clear() // refunded: Play no longer returns it
            advanceTo(1_000)
            assertTrue(c.retrier!!.activeTokens.isEmpty())
            assertFalse(entitlements.unlocked.value)
            val calls = store.ackCalls
            advanceTo(10 * 60_000L)
            assertEquals(calls, store.ackCalls)
        }

    @Test fun `keeps trying while the store is unreachable`() =
        runTest {
            val c = coordinator()
            store.ackResults += StoreCode.ERROR
            c.purchase(Host)
            store.queryCode = StoreCode.NETWORK_ERROR
            advanceTo(7_000)
            assertEquals(3, c.retrier!!.attempts)
            assertEquals(setOf("token-1"), c.retrier!!.activeTokens)
            store.queryCode = StoreCode.OK
            advanceTo(15_000)
            assertTrue(entitlements.unlocked.value)
        }

    @Test fun `cancelling the scope stops the loop`() =
        runTest {
            val scope = CoroutineScope(backgroundScope.coroutineContext + Job())
            val c = coordinator(scope = scope)
            store.ackResults += List(50) { StoreCode.ERROR }
            c.purchase(Host)
            advanceTo(3_000)
            assertEquals(2, c.retrier!!.attempts)
            scope.cancel()
            runCurrent()
            assertTrue(c.retrier!!.activeTokens.isEmpty())
            advanceTo(10 * 60_000L)
            assertEquals(2, c.retrier!!.attempts)
        }

    @Test fun `without a retry scope nothing loops (old behaviour)`() =
        runTest {
            val c = UnlockCoordinator(PlayBillingGateway(store, FakeStoreBillingClient.PRODUCT, emptyList()), entitlements)
            store.ackResults += StoreCode.ERROR
            assertEquals(PurchaseResult.Pending, c.purchase(Host))
            assertEquals(null, c.retrier)
            advanceTo(60_000)
            assertEquals(1, store.ackCalls)
        }
}
