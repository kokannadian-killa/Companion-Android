package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.UnavailableBillingGateway

/**
 * Release builds: no store integration yet, so purchases and restores report "store unavailable".
 * TODO(licensing): swap in the Play Billing gateway once Ko picks the price (docs/PLAY_SUBMISSION.md §5).
 */
object BillingGateways {
    fun create(): BillingGateway = UnavailableBillingGateway
}
