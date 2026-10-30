package com.kokannadian.companion.licensing.billing

/**
 * The one-time "full unlock" purchase, behind an interface so the app does not depend on a store SDK here.
 * [PlayBillingGateway] is the Play implementation (the Play Billing Library itself is only in `:licensing-play`, used by
 * play release builds with `-PplayBilling=true`). Debug builds and tests use `FakeBillingGateway`.
 *
 * Rules any real implementation must follow (Play Billing integration guide,
 * https://developer.android.com/google/play/billing/integrate):
 * - Grant the unlock only for a completed purchase, never for [PurchaseResult.Pending].
 * - [acknowledge] a purchase after granting it; Play refunds purchases not acknowledged within three days (licence-tester
 *   test purchases: 3 minutes, https://developer.android.com/google/play/billing/test).
 * - Check [queryFullUnlock] on start/resume: a pending purchase can complete while the app is closed.
 */
interface BillingGateway {
    /** The localized price of the unlock as the store formats it (e.g. "US$9.99"), for the paywall button. */
    suspend fun fullUnlockPrice(): PriceResult

    /** Starts the store's purchase sheet. [host] carries the Activity in a real implementation. */
    suspend fun purchaseFullUnlock(host: BillingHost): PurchaseResult

    /** Whether the unlock is owned (also how "Restore purchase" works: the store reports past purchases). */
    suspend fun queryFullUnlock(): OwnershipResult

    /** Tells the store the purchase was delivered. Safe to call again for an already acknowledged purchase. */
    suspend fun acknowledge(purchase: FullUnlockPurchase): AcknowledgeResult

    /** Called when the store reports a purchase change outside [purchaseFullUnlock] (e.g. a pending payment completed). */
    fun setOnPurchasesChanged(listener: () -> Unit) = Unit

    /** Called each time the store connection is (re)established (`onBillingSetupFinished` OK). */
    fun setOnConnected(listener: () -> Unit) = Unit
}

/** Opaque handle for whatever the store needs to show UI (an Activity on Play). Keeps this API JVM-testable. */
interface BillingHost

/** A completed purchase of the unlock. [token] identifies it to the store; it is not a secret key. */
data class FullUnlockPurchase(
    val token: String,
    val acknowledged: Boolean,
)

sealed interface PriceResult {
    data class Available(
        val formattedPrice: String,
    ) : PriceResult

    data class Failed(
        val error: BillingError,
    ) : PriceResult
}

sealed interface PurchaseResult {
    data class Purchased(
        val purchase: FullUnlockPurchase,
    ) : PurchaseResult

    /** Payment not finished yet (e.g. cash at a shop). Do not unlock; re-check with [BillingGateway.queryFullUnlock]. */
    data object Pending : PurchaseResult

    data object Cancelled : PurchaseResult

    data object AlreadyOwned : PurchaseResult

    data class Failed(
        val error: BillingError,
    ) : PurchaseResult
}

sealed interface OwnershipResult {
    data class Owned(
        val purchase: FullUnlockPurchase,
    ) : OwnershipResult

    data object Pending : OwnershipResult

    data object NotOwned : OwnershipResult

    /** Could not reach the store. Keep the cached entitlement (offline grace); do not revoke. */
    data class Failed(
        val error: BillingError,
    ) : OwnershipResult
}

sealed interface AcknowledgeResult {
    data object Acknowledged : AcknowledgeResult

    data class Failed(
        val error: BillingError,
    ) : AcknowledgeResult
}

data class BillingError(
    val kind: Kind,
    val debugMessage: String? = null,
) {
    enum class Kind { SERVICE_UNAVAILABLE, NETWORK, ITEM_UNAVAILABLE, DEVELOPER_ERROR, UNKNOWN }
}
