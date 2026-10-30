package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.licensing.billing.FakeBillingGateway
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Debug-variant only: test APKs built from debug are never trial-limited (unless -PenforceLicensing=true). */
class DebugLicensingTest {
    @Test
    fun `debug build does not enforce licensing`() {
        assertFalse(BuildConfig.LICENSING_ENFORCED)
        assertFalse(BuildConfig.FORCE_UNLOCKED)
    }

    @Test
    fun `debug build uses the fake store`() {
        assertTrue(BillingGateways.create { error("not needed") } is FakeBillingGateway)
    }
}
