package com.kokannadian.companion.licensing.billing

/**
 * Release-build [BillingGateway] unless the build opts into Play Billing (`-PplayBilling=true`, play flavor only;
 * docs/PLAY_SUBMISSION.md §6): every call cleanly reports
 * [BillingError.Kind.SERVICE_UNAVAILABLE], so the paywall shows "store unavailable" and nothing is granted or revoked
 * ([UnlockCoordinator] keeps the cached entitlement on failure).
 *
 * Default for every release build until Ko confirms the price model and creates the product in Play Console
 * (docs/STORE.md decisions 7–8, docs/PLAY_SUBMISSION.md §5); [PlayBillingGateway] is the Play implementation.
 */
object UnavailableBillingGateway : BillingGateway {
    private val unavailable = BillingError(BillingError.Kind.SERVICE_UNAVAILABLE, "Store billing is not available in this build")

    override suspend fun fullUnlockPrice(): PriceResult = PriceResult.Failed(unavailable)

    override suspend fun purchaseFullUnlock(host: BillingHost): PurchaseResult = PurchaseResult.Failed(unavailable)

    override suspend fun queryFullUnlock(): OwnershipResult = OwnershipResult.Failed(unavailable)

    override suspend fun acknowledge(purchase: FullUnlockPurchase): AcknowledgeResult = AcknowledgeResult.Failed(unavailable)
}
