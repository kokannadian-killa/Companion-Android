package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.EntitlementRepository
import com.kokannadian.companion.licensing.TrialClock
import com.kokannadian.companion.licensing.billing.AcknowledgeResult
import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.BillingHost
import com.kokannadian.companion.licensing.billing.FullUnlockPurchase
import com.kokannadian.companion.licensing.billing.OwnershipResult
import com.kokannadian.companion.licensing.billing.PriceResult
import com.kokannadian.companion.licensing.billing.PurchaseResult
import kotlinx.coroutines.flow.MutableStateFlow

/** Records every call, in order, so tests can check what was counted and when. */
class RecordingEntitlements(
    initial: Entitlement,
) : EntitlementRepository {
    override val entitlement = MutableStateFlow(initial)
    val calls = mutableListOf<String>()

    val messages get() = calls.count { it == "recordMessage" }

    override suspend fun recordMessage() {
        calls += "recordMessage"
    }

    override suspend fun checkpoint() {
        calls += "checkpoint"
    }

    override suspend fun setUnlocked(unlocked: Boolean) {
        calls += "setUnlocked($unlocked)"
        if (unlocked) entitlement.value = Entitlement.Unlocked
    }
}

/** Store stub (FakeBillingGateway is debug-only, these tests run for release too). */
class ScriptedGateway(
    var ownership: OwnershipResult,
    val log: MutableList<String> = mutableListOf(),
) : BillingGateway {
    override suspend fun fullUnlockPrice(): PriceResult = PriceResult.Available("{{price}}")

    override suspend fun purchaseFullUnlock(host: BillingHost): PurchaseResult = PurchaseResult.Cancelled

    override suspend fun queryFullUnlock(): OwnershipResult {
        log += "queryFullUnlock"
        return ownership
    }

    override suspend fun acknowledge(purchase: FullUnlockPurchase): AcknowledgeResult = AcknowledgeResult.Acknowledged
}

class TestClock(
    var wall: Long = 1_700_000_000_000,
    var elapsed: Long = 10_000,
) : TrialClock {
    override fun wallMillis() = wall

    override fun elapsedRealtimeMillis() = elapsed

    override fun bootCount(): Int? = 1
}
