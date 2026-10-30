package com.kokannadian.companion.licensing.billing

import com.kokannadian.companion.licensing.EntitlementRepository

/**
 * Glue between [BillingGateway] and [EntitlementRepository]: grants, acknowledges and restores the unlock,
 * and keeps the cached entitlement when the store cannot be reached.
 */
class UnlockCoordinator(
    private val billing: BillingGateway,
    private val entitlements: EntitlementRepository,
) {
    /** Buy flow from the paywall's unlock button. */
    suspend fun purchase(host: BillingHost): PurchaseResult {
        val result = billing.purchaseFullUnlock(host)
        when (result) {
            is PurchaseResult.Purchased -> grant(result.purchase)
            PurchaseResult.AlreadyOwned -> restore()
            else -> Unit
        }
        return result
    }

    /** "Restore purchase", and the check to run on app start / resume. */
    suspend fun restore(): OwnershipResult {
        val result = billing.queryFullUnlock()
        when (result) {
            is OwnershipResult.Owned -> grant(result.purchase)
            OwnershipResult.NotOwned -> entitlements.setUnlocked(false) // e.g. refunded
            OwnershipResult.Pending, is OwnershipResult.Failed -> Unit // keep whatever is cached
        }
        return result
    }

    private suspend fun grant(purchase: FullUnlockPurchase) {
        entitlements.setUnlocked(true)
        // A failed acknowledge is retried by the next restore(); the purchase stays granted meanwhile.
        if (!purchase.acknowledged) billing.acknowledge(purchase)
    }
}
