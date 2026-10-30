package com.kokannadian.companion.licensing.billing

import com.kokannadian.companion.licensing.EntitlementRepository

/**
 * Glue between [BillingGateway] and [EntitlementRepository]: grants, acknowledges and restores the unlock,
 * and keeps the cached entitlement when the store cannot be reached.
 *
 * The unlock is granted only for a PURCHASED purchase that is acknowledged (already, or by [grant] just now). If the
 * acknowledgement fails, nothing is granted and the result reads as pending; the next [restore] (every resume) tries
 * again, well inside Play's three-day window.
 */
class UnlockCoordinator(
    private val billing: BillingGateway,
    private val entitlements: EntitlementRepository,
) {
    /** Buy flow from the paywall's unlock button. */
    suspend fun purchase(host: BillingHost): PurchaseResult =
        when (val result = billing.purchaseFullUnlock(host)) {
            is PurchaseResult.Purchased -> if (grant(result.purchase)) result else PurchaseResult.Pending
            PurchaseResult.AlreadyOwned -> {
                restore()
                result
            }
            else -> result
        }

    /** "Restore purchase", and the check to run on app start / resume. */
    suspend fun restore(): OwnershipResult =
        when (val result = billing.queryFullUnlock()) {
            is OwnershipResult.Owned -> if (grant(result.purchase)) result else OwnershipResult.Pending
            OwnershipResult.NotOwned -> {
                entitlements.setUnlocked(false) // e.g. refunded
                result
            }
            OwnershipResult.Pending, is OwnershipResult.Failed -> result // keep whatever is cached
        }

    /** Acknowledges if needed, then unlocks. False (nothing granted, cache untouched) if the acknowledgement failed. */
    private suspend fun grant(purchase: FullUnlockPurchase): Boolean {
        if (!purchase.acknowledged && billing.acknowledge(purchase) !is AcknowledgeResult.Acknowledged) return false
        entitlements.setUnlocked(true)
        return true
    }
}
