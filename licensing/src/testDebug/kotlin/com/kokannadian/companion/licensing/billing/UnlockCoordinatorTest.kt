package com.kokannadian.companion.licensing.billing

import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.EntitlementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class UnlockCoordinatorTest {
    private class InMemoryEntitlements : EntitlementRepository {
        val unlocked = MutableStateFlow(false)
        override val entitlement: Flow<Entitlement> =
            unlocked.map { if (it) Entitlement.Unlocked else Entitlement.Trial(Duration.ofDays(1), 10) }

        override suspend fun recordMessage() = Unit

        override suspend fun checkpoint() = Unit

        override suspend fun setUnlocked(unlocked: Boolean) {
            this.unlocked.value = unlocked
        }
    }

    private val billing = FakeBillingGateway()
    private val entitlements = InMemoryEntitlements()
    private val coordinator = UnlockCoordinator(billing, entitlements)

    @Test
    fun `successful purchase unlocks and acknowledges`() =
        runTest {
            val result = coordinator.purchase(FakeBillingGateway.DebugHost)
            assertTrue(result is PurchaseResult.Purchased)
            assertTrue(entitlements.unlocked.value)
            assertTrue(billing.acknowledged)
        }

    @Test
    fun `pending, cancelled and failed purchases do not unlock`() =
        runTest {
            for (next in listOf(
                FakeBillingGateway.NextPurchase.PENDING,
                FakeBillingGateway.NextPurchase.CANCEL,
                FakeBillingGateway.NextPurchase.FAIL,
            )) {
                billing.nextPurchase = next
                coordinator.purchase(FakeBillingGateway.DebugHost)
                assertFalse(entitlements.unlocked.value)
                assertFalse(billing.acknowledged)
            }
            assertEquals(3, billing.purchaseCalls)
        }

    @Test
    fun `restore finds an existing purchase`() =
        runTest {
            val owner = FakeBillingGateway(owned = true)
            val result = UnlockCoordinator(owner, entitlements).restore()
            assertTrue(result is OwnershipResult.Owned)
            assertTrue(entitlements.unlocked.value)
            assertTrue(owner.acknowledged)
        }

    @Test
    fun `buying again reports already owned`() =
        runTest {
            coordinator.purchase(FakeBillingGateway.DebugHost)
            assertEquals(PurchaseResult.AlreadyOwned, coordinator.purchase(FakeBillingGateway.DebugHost))
            assertTrue(entitlements.unlocked.value)
        }

    @Test
    fun `refund revokes on next restore`() =
        runTest {
            coordinator.purchase(FakeBillingGateway.DebugHost)
            billing.revoke()
            assertEquals(OwnershipResult.NotOwned, coordinator.restore())
            assertFalse(entitlements.unlocked.value)
        }

    @Test
    fun `fake price is a placeholder`() =
        runTest {
            assertEquals(PriceResult.Available("{{price}}"), billing.fullUnlockPrice())
        }
}
