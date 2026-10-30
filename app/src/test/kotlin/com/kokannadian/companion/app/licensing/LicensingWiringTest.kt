package com.kokannadian.companion.app.licensing

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.kokannadian.companion.licensing.AlwaysUnlockedEntitlementRepository
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.R
import com.kokannadian.companion.licensing.billing.BillingError
import com.kokannadian.companion.licensing.billing.FullUnlockPurchase
import com.kokannadian.companion.licensing.billing.OwnershipResult
import com.kokannadian.companion.licensing.billing.PurchaseResult
import com.kokannadian.companion.licensing.billing.UnavailableBillingGateway
import com.kokannadian.companion.licensing.billing.UnlockCoordinator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class LicensingWiringTest {
    private val trial = Entitlement.Trial(Duration.ofDays(1), 5)

    @Test
    fun `not enforced uses the always-unlocked repository and never builds the trial store`() =
        runTest {
            var built = false
            val repo =
                Licensing.entitlementsFor(enforced = false) {
                    built = true
                    RecordingEntitlements(trial)
                }
            assertSame(AlwaysUnlockedEntitlementRepository, repo)
            assertEquals(false, built)
            assertEquals(Entitlement.Unlocked, repo.entitlement.first())
            assertEquals(SendGate.Decision.SEND, SendGate(repo).admit())
        }

    @Test
    fun `enforced uses the trial repository`() {
        val trialRepo = RecordingEntitlements(trial)
        assertSame(trialRepo, Licensing.entitlementsFor(enforced = true) { trialRepo })
    }

    @Test
    fun `resume saves a trial checkpoint, then restores the purchase`() =
        runTest {
            val log = mutableListOf<String>()
            val repo = RecordingEntitlements(Entitlement.Expired(com.kokannadian.companion.licensing.ExpiryReason.TIME_UP))
            val gateway = ScriptedGateway(OwnershipResult.Owned(FullUnlockPurchase("t", acknowledged = true)), log)
            ResumeSync(repo, UnlockCoordinator(gateway, repo)).run()
            assertEquals(listOf("checkpoint", "setUnlocked(true)"), repo.calls)
            assertEquals(listOf("queryFullUnlock"), log)
            assertEquals(Entitlement.Unlocked, repo.entitlement.value)
        }

    @Test
    fun `resume with the store unavailable keeps the cached entitlement`() =
        runTest {
            val repo = RecordingEntitlements(trial)
            ResumeSync(repo, UnlockCoordinator(UnavailableBillingGateway, repo)).run()
            assertEquals(listOf("checkpoint"), repo.calls)
            assertEquals(trial, repo.entitlement.value)
        }

    @Test
    fun `resume observer fires on every ON_RESUME only`() {
        var resumes = 0
        val owner =
            object : LifecycleOwner {
                val registry = LifecycleRegistry.createUnsafe(this)
                override val lifecycle: Lifecycle get() = registry
            }
        owner.registry.addObserver(Licensing.resumeObserver { resumes++ })
        owner.registry.currentState = Lifecycle.State.STARTED
        assertEquals(0, resumes)
        owner.registry.currentState = Lifecycle.State.RESUMED
        assertEquals(1, resumes)
        owner.registry.currentState = Lifecycle.State.STARTED // backgrounded
        owner.registry.currentState = Lifecycle.State.RESUMED // back again
        assertEquals(2, resumes)
    }

    @Test
    fun `unavailable gateway reports store unavailable everywhere`() =
        runTest {
            val g = UnavailableBillingGateway
            val kind = BillingError.Kind.SERVICE_UNAVAILABLE
            assertTrue((g.fullUnlockPrice() as com.kokannadian.companion.licensing.billing.PriceResult.Failed).error.kind == kind)
            assertTrue(
                (
                    g.purchaseFullUnlock(
                        object : com.kokannadian.companion.licensing.billing.BillingHost {},
                    ) as PurchaseResult.Failed
                ).error.kind ==
                    kind,
            )
            assertTrue((g.queryFullUnlock() as OwnershipResult.Failed).error.kind == kind)
        }

    @Test
    fun `paywall messages`() {
        val err = BillingError(BillingError.Kind.SERVICE_UNAVAILABLE, "x")
        assertEquals(R.string.paywall_store_unavailable, PaywallMessages.forPurchase(PurchaseResult.Failed(err)))
        assertEquals(R.string.paywall_purchase_pending, PaywallMessages.forPurchase(PurchaseResult.Pending))
        assertNull(PaywallMessages.forPurchase(PurchaseResult.Cancelled))
        assertEquals(R.string.paywall_store_unavailable, PaywallMessages.forRestore(OwnershipResult.Failed(err)))
        assertEquals(R.string.paywall_nothing_to_restore, PaywallMessages.forRestore(OwnershipResult.NotOwned))
        assertEquals(R.string.paywall_restored, PaywallMessages.forRestore(OwnershipResult.Owned(FullUnlockPurchase("t", true))))
    }
}
