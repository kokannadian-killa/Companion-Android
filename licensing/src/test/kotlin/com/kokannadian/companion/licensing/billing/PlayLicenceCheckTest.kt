package com.kokannadian.companion.licensing.billing

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kokannadian.companion.licensing.AlwaysUnlockedEntitlementRepository
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.ExpiryReason
import com.kokannadian.companion.licensing.FakeTrialClock
import com.kokannadian.companion.licensing.OfflineGrace
import com.kokannadian.companion.licensing.TrialEntitlementRepository
import com.kokannadian.companion.licensing.TrialLimits
import com.kokannadian.companion.licensing.billing.FakeStoreBillingClient.Companion.purchase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Duration

/**
 * The whole Play licence check on the JVM: [PlayBillingGateway] over [FakeStoreBillingClient] (standing in for
 * `BillingClient`), [UnlockCoordinator], and the real DataStore-backed [TrialEntitlementRepository] with its offline
 * grace window. No store, no network, no real product ID ([FakeStoreBillingClient.PRODUCT] is a test value).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayLicenceCheckTest {
    @get:Rule val tmp = TemporaryFolder()

    private object Host : BillingHost

    private val day = Duration.ofDays(1).toMillis()
    private val grace = OfflineGrace.DEFAULT.toMillis()
    private val clock = FakeTrialClock()
    private val store = FakeStoreBillingClient()
    private val gateway = PlayBillingGateway(store, FakeStoreBillingClient.PRODUCT, retryDelaysMs = emptyList())

    /** Runs [block] with a fresh trial repository on a temp DataStore, closed afterwards. */
    private fun licence(block: suspend TestScope.(TrialEntitlementRepository, UnlockCoordinator) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val job = SupervisorJob()
            val dataStore =
                PreferenceDataStoreFactory.create(scope = CoroutineScope(coroutineContext + job)) {
                    tmp.root.resolve("licensing.preferences_pb")
                }
            val repo = TrialEntitlementRepository(dataStore, clock, TrialLimits(Duration.ofDays(3), 50))
            repo.checkpoint() // app start: the trial begins
            block(repo, UnlockCoordinator(gateway, repo))
            job.cancelAndJoin()
        }

    private suspend fun TrialEntitlementRepository.now() = entitlement.first()

    /** A Play "restore on start / resume" after [millis] of real time. */
    private suspend fun TrialEntitlementRepository.resumeAfter(
        millis: Long,
        coordinator: UnlockCoordinator,
    ): OwnershipResult {
        clock.pass(millis)
        checkpoint()
        return coordinator.restore()
    }

    @Test fun `flag off (debug and test builds, K13) is always unlocked whatever the store says`() =
        runTest {
            val repo = AlwaysUnlockedEntitlementRepository
            val coordinator = UnlockCoordinator(UnavailableBillingGateway, repo)
            assertTrue(coordinator.restore() is OwnershipResult.Failed)
            repo.setUnlocked(false)
            repeat(500) { repo.recordMessage() }
            assertEquals(Entitlement.Unlocked, repo.entitlement.first())

            store.owned.clear() // a real store that reports nothing owned changes nothing either
            assertEquals(OwnershipResult.NotOwned, UnlockCoordinator(gateway, repo).restore())
            assertEquals(Entitlement.Unlocked, repo.entitlement.first())
        }

    @Test fun `purchased and already acknowledged unlocks without acknowledging again`() =
        licence { repo, coordinator ->
            store.onLaunch = { StoreCode.OK to listOf(purchase(acknowledged = true)) }
            assertEquals(PurchaseResult.Purchased(FullUnlockPurchase("token-1", acknowledged = true)), coordinator.purchase(Host))
            assertEquals(0, store.ackCalls)
            assertEquals(Entitlement.Unlocked, repo.now())
        }

    @Test fun `purchased but unacknowledged is acknowledged, then unlocked`() =
        licence { repo, coordinator ->
            coordinator.purchase(Host)
            assertEquals(listOf("token-1"), store.acknowledged)
            assertEquals(Entitlement.Unlocked, repo.now())
        }

    @Test fun `pending stays locked and is not acknowledged`() =
        licence { repo, coordinator ->
            repeat(50) { repo.recordMessage() }
            store.onLaunch = { StoreCode.OK to listOf(purchase(state = StorePurchase.State.PENDING)) }
            assertEquals(PurchaseResult.Pending, coordinator.purchase(Host))
            assertEquals(OwnershipResult.Pending, coordinator.restore())
            assertEquals(0, store.ackCalls)
            assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), repo.now())
        }

    @Test fun `restore on start finds an earlier purchase, acknowledges it, and unlocks`() =
        licence { repo, coordinator ->
            repeat(50) { repo.recordMessage() }
            store.owned += purchase(acknowledged = false) // bought on another phone / before a reinstall
            assertEquals(OwnershipResult.Owned(FullUnlockPurchase("token-1", acknowledged = false)), coordinator.restore())
            assertEquals(listOf("token-1"), store.acknowledged)
            assertEquals(Entitlement.Unlocked, repo.now())
        }

    @Test fun `restore with nothing owned stays locked`() =
        licence { repo, coordinator ->
            repeat(50) { repo.recordMessage() }
            assertEquals(OwnershipResult.NotOwned, coordinator.restore())
            assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), repo.now())
        }

    @Test fun `offline within the grace window stays unlocked`() =
        licence { repo, coordinator ->
            coordinator.purchase(Host)
            store.queryCode = StoreCode.NETWORK_ERROR
            assertTrue(repo.resumeAfter(grace - day, coordinator) is OwnershipResult.Failed)
            assertEquals(Entitlement.Unlocked, repo.now())
            clock.pass(day) // exactly at the end of the window
            assertEquals(Entitlement.Unlocked, repo.now())
        }

    @Test fun `offline beyond the grace window locks, and the next store confirmation unlocks again`() =
        licence { repo, coordinator ->
            coordinator.purchase(Host)
            store.queryCode = StoreCode.SERVICE_UNAVAILABLE
            repo.resumeAfter(grace + 1, coordinator)
            assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), repo.now())

            store.queryCode = StoreCode.OK // back online: "Restore purchase" or the next resume
            assertTrue(coordinator.restore() is OwnershipResult.Owned)
            assertEquals(Entitlement.Unlocked, repo.now())
            clock.pass(grace - day)
            assertEquals(Entitlement.Unlocked, repo.now())
        }

    @Test fun `online resumes keep refreshing the window`() =
        licence { repo, coordinator ->
            coordinator.purchase(Host)
            repeat(3) { repo.resumeAfter(grace - day, coordinator) }
            assertEquals(Entitlement.Unlocked, repo.now())
        }

    @Test fun `billing unavailable grants nothing, revokes nothing, and leaves the trial as it was`() =
        licence { repo, coordinator ->
            store.connectResults += StoreCode.BILLING_UNAVAILABLE
            val failed = coordinator.purchase(Host)
            assertEquals(PurchaseResult.Failed(BillingError(BillingError.Kind.SERVICE_UNAVAILABLE, "BILLING_UNAVAILABLE")), failed)
            assertEquals(0, store.launches)
            assertTrue(repo.now() is Entitlement.Trial)

            val unavailable = UnlockCoordinator(UnavailableBillingGateway, repo) // release builds without -PplayBilling
            assertTrue(unavailable.purchase(Host) is PurchaseResult.Failed)
            assertTrue(unavailable.restore() is OwnershipResult.Failed)
            assertTrue(repo.now() is Entitlement.Trial)

            coordinator.purchase(Host) // a bought unlock survives a store that later becomes unavailable
            assertTrue(unavailable.restore() is OwnershipResult.Failed)
            assertEquals(Entitlement.Unlocked, repo.now())
        }

    @Test fun `a refund seen online locks at once, inside the grace window`() =
        licence { repo, coordinator ->
            coordinator.purchase(Host)
            store.owned.clear()
            assertEquals(OwnershipResult.NotOwned, repo.resumeAfter(day, coordinator))
            assertTrue(repo.now() is Entitlement.Trial)
        }

    @Test fun `messages are not counted against the trial while unlocked`() =
        licence { repo, coordinator ->
            coordinator.purchase(Host)
            repeat(10) { repo.recordMessage() }
            store.owned.clear()
            coordinator.restore() // refunded
            assertEquals(Entitlement.Trial(Duration.ofDays(3), 50), repo.now())
        }
}
