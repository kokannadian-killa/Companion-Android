package com.kokannadian.companion.licensing.billing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [BillingGateway] for Google Play: the one-time unlock [productId] through a [StoreBillingClient].
 * Follows https://developer.android.com/google/play/billing/integrate:
 * - connects lazily and retries transient failures ([retryDelaysMs]); a call that finds the service disconnected
 *   reconnects and runs once more;
 * - a purchase counts only in the PURCHASED state; PENDING (and an unknown state) is reported as pending, never owned;
 * - [acknowledge] retries transient failures; [UnlockCoordinator] unlocks only after it succeeds, and keeps retrying
 *   with [AcknowledgementRetrier] (Play refunds unacknowledged purchases after 3 days, licence-tester test purchases
 *   after 3 minutes);
 * - every successful (re)connection calls the listener set with [setOnConnected], so unacknowledged purchases are retried;
 * - purchases that finish while no purchase sheet is waiting (a pending payment completing, a purchase made outside
 *   the app) call the listener set with [setOnPurchasesChanged], which re-runs the restore.
 *
 * On-device only: there is no server-side verification of the purchase token (docs/STORE.md, "Licence-check approach per store").
 */
class PlayBillingGateway(
    private val client: StoreBillingClient,
    private val productId: String,
    private val retryDelaysMs: List<Long> = listOf(1_000, 3_000),
) : BillingGateway {
    private val connectLock = Mutex()
    private var product: StoreProduct? = null
    private var waiting: CompletableDeferred<PurchaseResult>? = null

    @Volatile private var onChanged: (() -> Unit)? = null

    @Volatile private var onConnected: (() -> Unit)? = null

    init {
        client.setPurchasesListener(::onPurchasesUpdated)
        client.setConnectionListener { code -> if (code == StoreCode.OK) onConnected?.invoke() }
    }

    override fun setOnConnected(listener: () -> Unit) {
        onConnected = listener
    }

    override fun setOnPurchasesChanged(listener: () -> Unit) {
        onChanged = listener
    }

    override suspend fun fullUnlockPrice(): PriceResult =
        when (val q = product()) {
            is ProductQuery.Found ->
                q.product.formattedPrice?.let { PriceResult.Available(it) }
                    ?: PriceResult.Failed(BillingError(BillingError.Kind.ITEM_UNAVAILABLE, "no one-time offer"))
            is ProductQuery.Failed -> PriceResult.Failed(errorFor(q.code))
        }

    override suspend fun purchaseFullUnlock(host: BillingHost): PurchaseResult {
        val found =
            when (val q = product()) {
                is ProductQuery.Found -> q.product
                is ProductQuery.Failed -> return PurchaseResult.Failed(errorFor(q.code))
            }
        val result = CompletableDeferred<PurchaseResult>()
        synchronized(this) {
            if (waiting?.isActive == true) {
                return PurchaseResult.Failed(BillingError(BillingError.Kind.DEVELOPER_ERROR, "a purchase is already open"))
            }
            waiting = result
        }
        try {
            val code = call({ it }, { it }) { client.launchPurchase(host, found) }
            if (code != StoreCode.OK) return launchFailure(code)
            return result.await()
        } finally {
            synchronized(this) { if (waiting === result) waiting = null }
        }
    }

    override suspend fun queryFullUnlock(): OwnershipResult {
        val q = call(PurchasesQuery::code, { PurchasesQuery(it) }) { client.queryPurchases() }
        if (q.code != StoreCode.OK) return OwnershipResult.Failed(errorFor(q.code))
        val mine = q.purchases.filter { productId in it.products }
        mine.firstOrNull { it.state == StorePurchase.State.PURCHASED }?.let { return OwnershipResult.Owned(it.toFullUnlock()) }
        return if (mine.isNotEmpty()) OwnershipResult.Pending else OwnershipResult.NotOwned
    }

    override suspend fun acknowledge(purchase: FullUnlockPurchase): AcknowledgeResult {
        if (purchase.acknowledged) return AcknowledgeResult.Acknowledged
        var code = StoreCode.ERROR
        for (attempt in 0..retryDelaysMs.size) {
            if (attempt > 0) delay(retryDelaysMs[attempt - 1])
            code = call({ it }, { it }) { client.acknowledge(purchase.token) }
            if (code == StoreCode.OK) return AcknowledgeResult.Acknowledged
            if (code !in TRANSIENT) break
        }
        return AcknowledgeResult.Failed(errorFor(code))
    }

    private fun onPurchasesUpdated(
        code: StoreCode,
        purchases: List<StorePurchase>,
    ) {
        val waiter = synchronized(this) { waiting?.takeIf { it.isActive } }
        when {
            waiter != null -> waiter.complete(purchaseResult(code, purchases))
            code == StoreCode.OK && purchases.any { productId in it.products } -> onChanged?.invoke()
        }
    }

    private fun purchaseResult(
        code: StoreCode,
        purchases: List<StorePurchase>,
    ): PurchaseResult =
        when (code) {
            StoreCode.OK -> {
                val mine = purchases.firstOrNull { productId in it.products }
                when {
                    mine == null -> PurchaseResult.Failed(BillingError(BillingError.Kind.UNKNOWN, "no purchase for $productId"))
                    mine.state == StorePurchase.State.PURCHASED -> PurchaseResult.Purchased(mine.toFullUnlock())
                    else -> PurchaseResult.Pending
                }
            }
            else -> launchFailure(code)
        }

    private fun launchFailure(code: StoreCode): PurchaseResult =
        when (code) {
            StoreCode.USER_CANCELED -> PurchaseResult.Cancelled
            StoreCode.ITEM_ALREADY_OWNED -> PurchaseResult.AlreadyOwned
            else -> PurchaseResult.Failed(errorFor(code))
        }

    /** The product, queried once per process; failures are not cached so the next call retries. */
    private suspend fun product(): ProductQuery {
        product?.let { return ProductQuery.Found(it) }
        val q = call({ (it as? ProductQuery.Failed)?.code ?: StoreCode.OK }, { ProductQuery.Failed(it) }) { client.queryProduct(productId) }
        if (q is ProductQuery.Found) product = q.product
        return q
    }

    /** Connects if needed, runs [block], and runs it once more after a reconnect if the service had disconnected. */
    private suspend fun <T> call(
        codeOf: (T) -> StoreCode,
        failed: (StoreCode) -> T,
        block: suspend () -> T,
    ): T {
        var result = failed(StoreCode.SERVICE_DISCONNECTED)
        repeat(2) {
            val connected = connect()
            if (connected != StoreCode.OK) return failed(connected)
            result = block()
            if (codeOf(result) != StoreCode.SERVICE_DISCONNECTED) return result
        }
        return result
    }

    private suspend fun connect(): StoreCode =
        connectLock.withLock {
            if (client.isReady) return StoreCode.OK
            var code = StoreCode.ERROR
            for (attempt in 0..retryDelaysMs.size) {
                if (attempt > 0) delay(retryDelaysMs[attempt - 1])
                code = client.connect()
                if (code == StoreCode.OK || code !in TRANSIENT) return code
            }
            code
        }

    private fun StorePurchase.toFullUnlock() = FullUnlockPurchase(token = token, acknowledged = acknowledged)

    companion object {
        /** Worth retrying: the service or the network may come back. */
        val TRANSIENT =
            setOf(StoreCode.SERVICE_DISCONNECTED, StoreCode.SERVICE_UNAVAILABLE, StoreCode.NETWORK_ERROR, StoreCode.ERROR)

        fun errorFor(code: StoreCode): BillingError {
            val kind =
                when (code) {
                    StoreCode.SERVICE_DISCONNECTED, StoreCode.SERVICE_UNAVAILABLE, StoreCode.BILLING_UNAVAILABLE ->
                        BillingError.Kind.SERVICE_UNAVAILABLE
                    StoreCode.NETWORK_ERROR -> BillingError.Kind.NETWORK
                    StoreCode.ITEM_UNAVAILABLE -> BillingError.Kind.ITEM_UNAVAILABLE
                    StoreCode.DEVELOPER_ERROR, StoreCode.FEATURE_NOT_SUPPORTED -> BillingError.Kind.DEVELOPER_ERROR
                    else -> BillingError.Kind.UNKNOWN
                }
            return BillingError(kind, code.name)
        }
    }
}
