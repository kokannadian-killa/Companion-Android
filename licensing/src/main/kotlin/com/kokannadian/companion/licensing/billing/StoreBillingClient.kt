package com.kokannadian.companion.licensing.billing

import android.app.Activity

/**
 * The few `BillingClient` calls [PlayBillingGateway] needs, without Play types, so the gateway's logic runs in JVM unit
 * tests against a fake (`FakeStoreBillingClient`). The real adapter is `PlayStoreBillingClient` in `:licensing-play`,
 * which is the only module that depends on the Play Billing Library.
 */
interface StoreBillingClient {
    val isReady: Boolean

    /** One `startConnection` attempt; [PlayBillingGateway] decides whether to retry. */
    suspend fun connect(): StoreCode

    /** `queryProductDetailsAsync` for one one-time (INAPP) product. */
    suspend fun queryProduct(productId: String): ProductQuery

    /** `launchBillingFlow`. The outcome arrives later through [setPurchasesListener]. Call on the main thread. */
    fun launchPurchase(
        host: BillingHost,
        product: StoreProduct,
    ): StoreCode

    /** `queryPurchasesAsync(INAPP)`: purchases the store still reports as owned or pending (not refunded). */
    suspend fun queryPurchases(): PurchasesQuery

    /** `acknowledgePurchase`. */
    suspend fun acknowledge(token: String): StoreCode

    /** The `PurchasesUpdatedListener`: results of [launchPurchase], and purchases completed elsewhere. */
    fun setPurchasesListener(listener: (StoreCode, List<StorePurchase>) -> Unit)

    /** Every `onBillingSetupFinished` result (first connection and reconnects). Call it after [isReady] is updated. */
    fun setConnectionListener(listener: (StoreCode) -> Unit) = Unit
}

/** `BillingClient.BillingResponseCode`, by name. */
enum class StoreCode {
    OK,
    USER_CANCELED,
    ITEM_ALREADY_OWNED,
    ITEM_NOT_OWNED,
    ITEM_UNAVAILABLE,
    SERVICE_DISCONNECTED,
    SERVICE_UNAVAILABLE,
    BILLING_UNAVAILABLE,
    NETWORK_ERROR,
    DEVELOPER_ERROR,
    FEATURE_NOT_SUPPORTED,
    ERROR,
}

/** A product as the store returned it. [native] carries the Play `ProductDetails` the purchase sheet needs. */
class StoreProduct(
    val productId: String,
    val formattedPrice: String?,
    val native: Any? = null,
)

sealed interface ProductQuery {
    data class Found(
        val product: StoreProduct,
    ) : ProductQuery

    data class Failed(
        val code: StoreCode,
    ) : ProductQuery
}

data class StorePurchase(
    val products: List<String>,
    val token: String,
    val state: State,
    val acknowledged: Boolean,
) {
    enum class State { PURCHASED, PENDING, UNSPECIFIED }
}

data class PurchasesQuery(
    val code: StoreCode,
    val purchases: List<StorePurchase> = emptyList(),
)

/** A [BillingHost] backed by the Activity the purchase sheet is shown over. */
interface BillingActivityHost : BillingHost {
    val activity: Activity
}
