package com.kokannadian.companion.licensing.billing

/**
 * Scripted [StoreBillingClient] standing in for Play's BillingClient: no store, no network, no money.
 * [onLaunch] decides what the purchase sheet "returns" through the purchases listener.
 */
class FakeStoreBillingClient : StoreBillingClient {
    override var isReady = false
    val connectResults = ArrayDeque<StoreCode>()
    var product: ProductQuery = ProductQuery.Found(StoreProduct(PRODUCT, "{{price}}"))
    var launchCode = StoreCode.OK
    var onLaunch: () -> Pair<StoreCode, List<StorePurchase>>? = { StoreCode.OK to listOf(purchase()) }
    val owned = mutableListOf<StorePurchase>()
    var queryCode = StoreCode.OK
    val ackResults = ArrayDeque<StoreCode>()
    var connects = 0
    var launches = 0
    val acknowledged = mutableListOf<String>()
    private var listener: (StoreCode, List<StorePurchase>) -> Unit = { _, _ -> }
    private var connectionListener: (StoreCode) -> Unit = {}

    /** Each owned-purchase query (for tests that count store round trips). */
    var queries = 0

    override suspend fun connect(): StoreCode {
        connects++
        return (connectResults.removeFirstOrNull() ?: StoreCode.OK).also {
            isReady = it == StoreCode.OK
            connectionListener(it) // like onBillingSetupFinished, after isReady is updated
        }
    }

    override fun setConnectionListener(listener: (StoreCode) -> Unit) {
        connectionListener = listener
    }

    /** The service dropped and Play reconnected it on its own: what a later onBillingSetupFinished(OK) delivers. */
    fun reconnect() {
        isReady = true
        connectionListener(StoreCode.OK)
    }

    override suspend fun queryProduct(productId: String) = product

    override fun launchPurchase(
        host: BillingHost,
        product: StoreProduct,
    ): StoreCode {
        launches++
        if (launchCode == StoreCode.OK) onLaunch()?.let { (code, purchases) -> update(code, purchases) }
        return launchCode
    }

    override suspend fun queryPurchases(): PurchasesQuery {
        queries++
        if (queryCode == StoreCode.SERVICE_DISCONNECTED) isReady = false
        return PurchasesQuery(queryCode, if (queryCode == StoreCode.OK) owned.toList() else emptyList())
    }

    /** Every acknowledgePurchase call, successful or not. */
    var ackCalls = 0

    override suspend fun acknowledge(token: String): StoreCode {
        ackCalls++
        val code = ackResults.removeFirstOrNull() ?: StoreCode.OK
        if (code == StoreCode.OK) {
            acknowledged += token
            owned.replaceAll { if (it.token == token) it.copy(acknowledged = true) else it }
        }
        return code
    }

    override fun setPurchasesListener(listener: (StoreCode, List<StorePurchase>) -> Unit) {
        this.listener = listener
    }

    /** What Play's PurchasesUpdatedListener would deliver; a PURCHASED or PENDING purchase also becomes "owned". */
    fun update(
        code: StoreCode,
        purchases: List<StorePurchase>,
    ) {
        if (code == StoreCode.OK) {
            purchases.forEach { p ->
                owned.removeAll { it.token == p.token }
                owned += p
            }
        }
        listener(code, purchases)
    }

    companion object {
        const val PRODUCT = "test_full_unlock"

        fun purchase(
            state: StorePurchase.State = StorePurchase.State.PURCHASED,
            acknowledged: Boolean = false,
            token: String = "token-1",
            product: String = PRODUCT,
        ) = StorePurchase(listOf(product), token, state, acknowledged)
    }
}
