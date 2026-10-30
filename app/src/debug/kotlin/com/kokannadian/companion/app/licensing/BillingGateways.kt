package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.FakeBillingGateway

/** Debug builds: in-memory fake store (no money, no network). Exercise it with `-PenforceLicensing=true`. */
object BillingGateways {
    fun create(): BillingGateway = FakeBillingGateway()
}
