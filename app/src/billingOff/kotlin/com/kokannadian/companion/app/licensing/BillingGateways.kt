package com.kokannadian.companion.app.licensing

import android.content.Context
import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.UnavailableBillingGateway

/**
 * playRelease without Play Billing (the default): purchases and restores report "store unavailable". With
 * -PplayBilling=true playRelease uses src/billingPlay instead (app/build.gradle.kts). directRelease is disabled.
 */
object BillingGateways {
    @Suppress("UNUSED_PARAMETER")
    fun create(app: () -> Context): BillingGateway = UnavailableBillingGateway
}
