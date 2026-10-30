package com.kokannadian.companion.licensing.billing

/**
 * In-memory [BillingGateway] for debug builds and tests. Lives in the `debug` source set, so it is not in release.
 * No store, no network, no real money: set [nextPurchase] to script what the "purchase sheet" returns.
 */
class FakeBillingGateway(
    var price: PriceResult = PriceResult.Available("{{price}}"),
    var nextPurchase: NextPurchase = NextPurchase.SUCCEED,
    owned: Boolean = false,
) : BillingGateway {
    enum class NextPurchase { SUCCEED, PENDING, CANCEL, FAIL }

    /** Store-side ownership. */
    var owned: Boolean = owned
        private set

    var acknowledged: Boolean = false
        private set

    var purchaseCalls: Int = 0
        private set

    /** Simulates a refund or a cleared test purchase. */
    fun revoke() {
        owned = false
        acknowledged = false
    }

    override suspend fun fullUnlockPrice(): PriceResult = price

    override suspend fun purchaseFullUnlock(host: BillingHost): PurchaseResult {
        purchaseCalls++
        if (owned) return PurchaseResult.AlreadyOwned
        return when (nextPurchase) {
            NextPurchase.SUCCEED -> {
                owned = true
                PurchaseResult.Purchased(current())
            }
            NextPurchase.PENDING -> PurchaseResult.Pending
            NextPurchase.CANCEL -> PurchaseResult.Cancelled
            NextPurchase.FAIL -> PurchaseResult.Failed(BillingError(BillingError.Kind.SERVICE_UNAVAILABLE, "fake failure"))
        }
    }

    override suspend fun queryFullUnlock(): OwnershipResult = if (owned) OwnershipResult.Owned(current()) else OwnershipResult.NotOwned

    override suspend fun acknowledge(purchase: FullUnlockPurchase): AcknowledgeResult {
        if (!owned || purchase.token != TOKEN) {
            return AcknowledgeResult.Failed(BillingError(BillingError.Kind.DEVELOPER_ERROR, "unknown purchase"))
        }
        acknowledged = true
        return AcknowledgeResult.Acknowledged
    }

    private fun current() = FullUnlockPurchase(token = TOKEN, acknowledged = acknowledged)

    /** Debug host for previews/tests; a real gateway needs an Activity-backed host. */
    object DebugHost : BillingHost

    private companion object {
        const val TOKEN = "fake-purchase-token"
    }
}
