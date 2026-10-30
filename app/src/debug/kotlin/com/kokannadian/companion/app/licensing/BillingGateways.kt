package com.kokannadian.companion.app.licensing

import android.content.Context
import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.FakeBillingGateway

/** Debug builds: in-memory fake store (no money, no network). Exercise it with `-PenforceLicensing=true`. */
object BillingGateways {
    @Suppress("UNUSED_PARAMETER")
    fun create(app: () -> Context): BillingGateway = FakeBillingGateway()
}
