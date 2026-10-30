package com.kokannadian.companion.app.licensing

import android.content.Context
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.PlayBillingGateway
import com.kokannadian.companion.licensing.play.PlayStoreBillingClient

/** Play release builds with -PplayBilling=true: Google Play Billing for the one-time unlock (-PunlockProductId). */
object BillingGateways {
    fun create(app: () -> Context): BillingGateway = PlayBillingGateway(PlayStoreBillingClient(app()), BuildConfig.UNLOCK_PRODUCT_ID)
}
