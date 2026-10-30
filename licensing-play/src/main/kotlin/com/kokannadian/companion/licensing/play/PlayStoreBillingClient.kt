package com.kokannadian.companion.licensing.play

import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.kokannadian.companion.licensing.billing.BillingActivityHost
import com.kokannadian.companion.licensing.billing.BillingHost
import com.kokannadian.companion.licensing.billing.ProductQuery
import com.kokannadian.companion.licensing.billing.PurchasesQuery
import com.kokannadian.companion.licensing.billing.StoreBillingClient
import com.kokannadian.companion.licensing.billing.StoreCode
import com.kokannadian.companion.licensing.billing.StoreProduct
import com.kokannadian.companion.licensing.billing.StorePurchase
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * [StoreBillingClient] over Play's `BillingClient` (Play Billing Library, version in gradle/libs.versions.toml).
 * Only translates calls and codes; the purchase logic and its tests are in `PlayBillingGateway` (:licensing).
 * Pending purchases are enabled for one-time products, as the library requires.
 */
class PlayStoreBillingClient(
    context: Context,
) : StoreBillingClient {
    @Volatile private var listener: (StoreCode, List<StorePurchase>) -> Unit = { _, _ -> }

    @Volatile private var connectionListener: (StoreCode) -> Unit = {}

    private val client: BillingClient =
        BillingClient
            .newBuilder(context.applicationContext)
            .setListener { result, purchases -> listener(result.code(), purchases.orEmpty().map { it.toStore() }) }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()

    override val isReady: Boolean get() = client.isReady

    override suspend fun connect(): StoreCode =
        suspendCancellableCoroutine { cont ->
            client.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        val code = result.code()
                        if (cont.isActive) cont.resume(code)
                        // First connection or a reconnect: PlayBillingGateway retries unacknowledged purchases on OK.
                        connectionListener(code)
                    }

                    override fun onBillingServiceDisconnected() {
                        if (cont.isActive) cont.resume(StoreCode.SERVICE_DISCONNECTED)
                    }
                },
            )
        }

    override suspend fun queryProduct(productId: String): ProductQuery =
        suspendCancellableCoroutine { cont ->
            val product =
                QueryProductDetailsParams.Product
                    .newBuilder()
                    .setProductId(productId)
                    .setProductType(ProductType.INAPP)
                    .build()
            val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
            client.queryProductDetailsAsync(params) { result, details ->
                val found = details.productDetailsList.firstOrNull { it.productId == productId }
                val answer =
                    when {
                        result.code() != StoreCode.OK -> ProductQuery.Failed(result.code())
                        found == null -> ProductQuery.Failed(StoreCode.ITEM_UNAVAILABLE) // in unfetchedProductList
                        else -> ProductQuery.Found(StoreProduct(productId, found.oneTimePurchaseOfferDetails?.formattedPrice, found))
                    }
                if (cont.isActive) cont.resume(answer)
            }
        }

    override fun launchPurchase(
        host: BillingHost,
        product: StoreProduct,
    ): StoreCode {
        val activity = (host as? BillingActivityHost)?.activity ?: return StoreCode.DEVELOPER_ERROR
        val details = product.native as? ProductDetails ?: return StoreCode.DEVELOPER_ERROR
        val params =
            BillingFlowParams
                .newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams
                            .newBuilder()
                            .setProductDetails(details)
                            .build(),
                    ),
                ).build()
        return client.launchBillingFlow(activity, params).code()
    }

    override suspend fun queryPurchases(): PurchasesQuery =
        suspendCancellableCoroutine { cont ->
            val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
            client.queryPurchasesAsync(params) { result, purchases ->
                if (cont.isActive) cont.resume(PurchasesQuery(result.code(), purchases.map { it.toStore() }))
            }
        }

    override suspend fun acknowledge(token: String): StoreCode =
        suspendCancellableCoroutine { cont ->
            val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()
            client.acknowledgePurchase(params) { result -> if (cont.isActive) cont.resume(result.code()) }
        }

    override fun setPurchasesListener(listener: (StoreCode, List<StorePurchase>) -> Unit) {
        this.listener = listener
    }

    override fun setConnectionListener(listener: (StoreCode) -> Unit) {
        connectionListener = listener
    }

    private fun Purchase.toStore() =
        StorePurchase(
            products = products,
            token = purchaseToken,
            state =
                when (purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> StorePurchase.State.PURCHASED
                    Purchase.PurchaseState.PENDING -> StorePurchase.State.PENDING
                    else -> StorePurchase.State.UNSPECIFIED
                },
            acknowledged = isAcknowledged,
        )

    private fun BillingResult.code(): StoreCode =
        when (responseCode) {
            BillingResponseCode.OK -> StoreCode.OK
            BillingResponseCode.USER_CANCELED -> StoreCode.USER_CANCELED
            BillingResponseCode.ITEM_ALREADY_OWNED -> StoreCode.ITEM_ALREADY_OWNED
            BillingResponseCode.ITEM_NOT_OWNED -> StoreCode.ITEM_NOT_OWNED
            BillingResponseCode.ITEM_UNAVAILABLE -> StoreCode.ITEM_UNAVAILABLE
            BillingResponseCode.SERVICE_DISCONNECTED -> StoreCode.SERVICE_DISCONNECTED
            BillingResponseCode.SERVICE_UNAVAILABLE -> StoreCode.SERVICE_UNAVAILABLE
            BillingResponseCode.BILLING_UNAVAILABLE -> StoreCode.BILLING_UNAVAILABLE
            BillingResponseCode.NETWORK_ERROR -> StoreCode.NETWORK_ERROR
            BillingResponseCode.DEVELOPER_ERROR -> StoreCode.DEVELOPER_ERROR
            BillingResponseCode.FEATURE_NOT_SUPPORTED -> StoreCode.FEATURE_NOT_SUPPORTED
            else -> StoreCode.ERROR
        }
}
