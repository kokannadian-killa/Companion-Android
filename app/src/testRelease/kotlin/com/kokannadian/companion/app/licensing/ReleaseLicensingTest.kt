package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.licensing.billing.UnavailableBillingGateway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Release-variant only: enforced by default; only an explicit -PforceUnlocked=true turns it off. */
class ReleaseLicensingTest {
    @Test
    fun `release enforces licensing unless forceUnlocked was passed`() {
        assertEquals(!BuildConfig.FORCE_UNLOCKED, BuildConfig.LICENSING_ENFORCED)
    }

    @Test
    fun `release uses the unavailable store until Play Billing lands`() {
        assertSame(UnavailableBillingGateway, BillingGateways.create())
    }
}
