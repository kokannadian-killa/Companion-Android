package com.kokannadian.companion.app.licensing

import android.content.Context
import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.UnavailableBillingGateway

/**
 * Release builds without Play Billing (the default, and every direct build): purchases and restores report
 * "store unavailable". Play release builds with -PplayBilling=true use src/billingPlay instead (app/build.gradle.kts).
 */
object BillingGateways {
    @Suppress("UNUSED_PARAMETER")
    fun create(app: () -> Context): BillingGateway = UnavailableBillingGateway
}
