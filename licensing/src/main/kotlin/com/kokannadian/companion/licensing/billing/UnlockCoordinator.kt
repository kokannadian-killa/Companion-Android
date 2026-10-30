package com.kokannadian.companion.licensing.billing

import com.kokannadian.companion.licensing.EntitlementRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Glue between [BillingGateway] and [EntitlementRepository]: grants, acknowledges and restores the unlock,
 * and keeps the cached entitlement when the store cannot be reached.
 *
 * The unlock is granted only for a PURCHASED purchase that is acknowledged (already, or by [grant] just now). If the
 * acknowledgement fails, nothing is granted and the result reads as pending. Play refunds a purchase that isn't
 * acknowledged within 3 days, but a licence tester's test purchase after only 3 minutes
 * (https://developer.android.com/google/play/billing/integrate, "Notify Google the purchase was processed";
 * https://developer.android.com/google/play/billing/test, "Test one-time products"). So with a [retryScope], a failed
 * acknowledgement starts an [AcknowledgementRetrier] loop (backoff that finishes its tight phase in about 90 s, then
 * every 30 s), and every new store connection retries unacknowledged purchases right away. The next [restore]
 * (every resume) also tries again. Without a [retryScope] (some tests) only [restore] retries.
 */
class UnlockCoordinator(
    private val billing: BillingGateway,
    private val entitlements: EntitlementRepository,
    private val retryScope: CoroutineScope? = null,
    retryPolicy: AckRetryPolicy = AckRetryPolicy(),
) {
    val retrier: AcknowledgementRetrier? =
        retryScope?.let { scope ->
            AcknowledgementRetrier(
                scope = scope,
                billing = billing,
                policy = retryPolicy,
                onAcknowledged = { entitlements.setUnlocked(true) },
                onGone = { entitlements.setUnlocked(false) },
            )
        }

    init {
        if (retryScope != null) billing.setOnConnected { onStoreConnected() }
    }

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

    /**
     * The store (re)connected (`onBillingSetupFinished` OK): retry any unacknowledged purchase now. A running loop for
     * the same token is woken up instead of starting a second one.
     */
    fun onStoreConnected() {
        val scope = retryScope ?: return
        scope.launch {
            val owned = billing.queryFullUnlock() as? OwnershipResult.Owned ?: return@launch
            if (owned.purchase.acknowledged) {
                entitlements.setUnlocked(true)
            } else {
                retrier?.schedule(owned.purchase, immediate = true)
            }
        }
    }

    /** Acknowledges if needed, then unlocks. False (nothing granted, cache untouched) if the acknowledgement failed. */
    private suspend fun grant(purchase: FullUnlockPurchase): Boolean {
        if (!purchase.acknowledged && billing.acknowledge(purchase) !is AcknowledgeResult.Acknowledged) {
            retrier?.schedule(purchase)
            return false
        }
        entitlements.setUnlocked(true)
        return true
    }
}
