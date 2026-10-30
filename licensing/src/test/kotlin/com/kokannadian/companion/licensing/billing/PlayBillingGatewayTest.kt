package com.kokannadian.companion.licensing.billing

import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.EntitlementRepository
import com.kokannadian.companion.licensing.billing.FakeStoreBillingClient.Companion.purchase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

/** [PlayBillingGateway] + [UnlockCoordinator] against [FakeStoreBillingClient]: every purchase state. */
class PlayBillingGatewayTest {
    private class Entitlements : EntitlementRepository {
        val unlocked = MutableStateFlow(false)
        override val entitlement: Flow<Entitlement> =
            unlocked.map {
                if (it) {
                    Entitlement.Unlocked
                } else {
                    Entitlement.Trial(
                        Duration.ofDays(1),
                        9,
                    )
                }
            }

        override suspend fun recordMessage() = Unit

        override suspend fun checkpoint() = Unit

        override suspend fun setUnlocked(unlocked: Boolean) {
            this.unlocked.value = unlocked
        }
    }

    private object Host : BillingHost

    private val store = FakeStoreBillingClient()
    private val gateway = PlayBillingGateway(store, FakeStoreBillingClient.PRODUCT)
    private val entitlements = Entitlements()
    private val coordinator = UnlockCoordinator(gateway, entitlements)

    private suspend fun unlocked() = entitlements.entitlement.first() == Entitlement.Unlocked

    @Test fun `success acknowledges, then unlocks`() =
        runTest {
            val result = coordinator.purchase(Host)
            assertEquals(PurchaseResult.Purchased(FullUnlockPurchase("token-1", acknowledged = false)), result)
            assertEquals(listOf("token-1"), store.acknowledged)
            assertTrue(unlocked())
        }

    @Test fun `pending does not unlock or acknowledge, and unlocks once the payment completes`() =
        runTest {
            store.onLaunch = { StoreCode.OK to listOf(purchase(StorePurchase.State.PENDING)) }
            assertEquals(PurchaseResult.Pending, coordinator.purchase(Host))
            assertEquals(OwnershipResult.Pending, coordinator.restore())
            assertFalse(unlocked())
            assertTrue(store.acknowledged.isEmpty())

            var changed = false
            gateway.setOnPurchasesChanged { changed = true }
            store.update(StoreCode.OK, listOf(purchase())) // payment completed while no sheet was open
            assertTrue(changed)
            assertTrue(coordinator.restore() is OwnershipResult.Owned)
            assertTrue(unlocked())
            assertEquals(listOf("token-1"), store.acknowledged)
        }

    @Test fun `cancelled does nothing`() =
        runTest {
            store.onLaunch = { StoreCode.USER_CANCELED to emptyList() }
            assertEquals(PurchaseResult.Cancelled, coordinator.purchase(Host))
            assertFalse(unlocked())
        }

    @Test fun `errors fail without unlocking`() =
        runTest {
            store.onLaunch = { StoreCode.ERROR to emptyList() }
            val failed = coordinator.purchase(Host) as PurchaseResult.Failed
            assertEquals(BillingError.Kind.UNKNOWN, failed.error.kind)

            store.launchCode = StoreCode.BILLING_UNAVAILABLE // the sheet can't even open
            assertEquals(BillingError.Kind.SERVICE_UNAVAILABLE, (coordinator.purchase(Host) as PurchaseResult.Failed).error.kind)

            store.product = ProductQuery.Failed(StoreCode.ITEM_UNAVAILABLE) // placeholder ID: Play doesn't know it
            val fresh = PlayBillingGateway(store, "TODO_KO_full_unlock")
            assertEquals(BillingError.Kind.ITEM_UNAVAILABLE, (fresh.fullUnlockPrice() as PriceResult.Failed).error.kind)
            assertFalse(unlocked())
        }

    @Test fun `already owned restores the existing purchase`() =
        runTest {
            store.owned += purchase(acknowledged = true)
            store.launchCode = StoreCode.ITEM_ALREADY_OWNED
            assertEquals(PurchaseResult.AlreadyOwned, coordinator.purchase(Host))
            assertTrue(unlocked())
            assertTrue(store.acknowledged.isEmpty()) // already acknowledged: not again
        }

    @Test fun `acknowledge failure grants nothing and is retried by the next restore`() =
        runTest {
            store.ackResults += listOf(StoreCode.ERROR, StoreCode.ERROR, StoreCode.ERROR) // first try + 2 retries
            assertEquals(PurchaseResult.Pending, coordinator.purchase(Host))
            assertFalse(unlocked())
            assertEquals(OwnershipResult.Owned(FullUnlockPurchase("token-1", false)), coordinator.restore())
            assertTrue(unlocked())
            assertEquals(listOf("token-1"), store.acknowledged)
        }

    @Test fun `acknowledge does not retry a permanent error`() =
        runTest {
            store.ackResults += StoreCode.DEVELOPER_ERROR
            val r = gateway.acknowledge(FullUnlockPurchase("token-1", false)) as AcknowledgeResult.Failed
            assertEquals(BillingError.Kind.DEVELOPER_ERROR, r.error.kind)
            assertTrue(store.acknowledged.isEmpty())
        }

    @Test fun `restore on start finds an owned purchase, ignores other products, and revokes a refund`() =
        runTest {
            store.owned += purchase(product = "something_else", token = "other")
            assertEquals(OwnershipResult.NotOwned, coordinator.restore())
            store.owned += purchase(acknowledged = true)
            assertTrue(coordinator.restore() is OwnershipResult.Owned)
            assertTrue(unlocked())
            store.owned.removeAll { it.token == "token-1" } // refunded: Play no longer returns it
            assertEquals(OwnershipResult.NotOwned, coordinator.restore())
            assertFalse(unlocked())
        }

    @Test fun `offline restore keeps the cached unlock`() =
        runTest {
            entitlements.setUnlocked(true)
            store.queryCode = StoreCode.NETWORK_ERROR
            assertEquals(BillingError.Kind.NETWORK, (coordinator.restore() as OwnershipResult.Failed).error.kind)
            assertTrue(unlocked())
        }

    @Test fun `connection retries transient failures, then gives up`() =
        runTest {
            store.connectResults += listOf(StoreCode.SERVICE_UNAVAILABLE, StoreCode.NETWORK_ERROR)
            assertEquals(PriceResult.Available("{{price}}"), gateway.fullUnlockPrice())
            assertEquals(3, store.connects)

            val other = FakeStoreBillingClient().apply { connectResults += List(3) { StoreCode.SERVICE_UNAVAILABLE } }
            val r = PlayBillingGateway(other, FakeStoreBillingClient.PRODUCT).queryFullUnlock() as OwnershipResult.Failed
            assertEquals(BillingError.Kind.SERVICE_UNAVAILABLE, r.error.kind)
            assertEquals(3, other.connects)

            val noPlay = FakeStoreBillingClient().apply { connectResults += StoreCode.BILLING_UNAVAILABLE }
            PlayBillingGateway(noPlay, FakeStoreBillingClient.PRODUCT).queryFullUnlock()
            assertEquals(1, noPlay.connects) // not transient: no retry
        }

    @Test fun `a disconnected service is reconnected and the call runs again`() =
        runTest {
            gateway.fullUnlockPrice() // connects
            store.queryCode = StoreCode.SERVICE_DISCONNECTED
            store.isReady = false
            assertTrue(gateway.queryFullUnlock() is OwnershipResult.Failed)
            assertEquals(3, store.connects) // initial + reconnect before each of the two tries
        }
}
