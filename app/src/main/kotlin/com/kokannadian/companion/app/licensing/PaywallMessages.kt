package com.kokannadian.companion.app.licensing

import androidx.annotation.StringRes
import com.kokannadian.companion.licensing.R
import com.kokannadian.companion.licensing.billing.OwnershipResult
import com.kokannadian.companion.licensing.billing.PurchaseResult

/** The paywall's one-line status after Unlock / Restore; null means say nothing (success, or the user cancelled). */
object PaywallMessages {
    @StringRes
    fun forPurchase(result: PurchaseResult): Int? =
        when (result) {
            is PurchaseResult.Purchased, PurchaseResult.AlreadyOwned, PurchaseResult.Cancelled -> null
            PurchaseResult.Pending -> R.string.paywall_purchase_pending
            is PurchaseResult.Failed -> R.string.paywall_store_unavailable
        }

    @StringRes
    fun forRestore(result: OwnershipResult): Int? =
        when (result) {
            is OwnershipResult.Owned -> R.string.paywall_restored
            OwnershipResult.Pending -> R.string.paywall_purchase_pending
            OwnershipResult.NotOwned -> R.string.paywall_nothing_to_restore
            is OwnershipResult.Failed -> R.string.paywall_store_unavailable
        }
}
