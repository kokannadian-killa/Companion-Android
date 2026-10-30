package com.kokannadian.companion.licensing.billing

/**
 * Release-build [BillingGateway] until the real store integration exists: every call cleanly reports
 * [BillingError.Kind.SERVICE_UNAVAILABLE], so the paywall shows "store unavailable" and nothing is granted or revoked
 * ([UnlockCoordinator] keeps the cached entitlement on failure).
 *
 * TODO(licensing): replace with a Play Billing implementation once Ko confirms the price model and the product exists
 *  in Play Console (docs/STORE.md decisions 7–8, docs/PLAY_SUBMISSION.md §5). No billing library or product ID here.
 */
object UnavailableBillingGateway : BillingGateway {
    private val unavailable = BillingError(BillingError.Kind.SERVICE_UNAVAILABLE, "Store billing is not available in this build")

    override suspend fun fullUnlockPrice(): PriceResult = PriceResult.Failed(unavailable)

    override suspend fun purchaseFullUnlock(host: BillingHost): PurchaseResult = PurchaseResult.Failed(unavailable)

    override suspend fun queryFullUnlock(): OwnershipResult = OwnershipResult.Failed(unavailable)

    override suspend fun acknowledge(purchase: FullUnlockPurchase): AcknowledgeResult = AcknowledgeResult.Failed(unavailable)
}
