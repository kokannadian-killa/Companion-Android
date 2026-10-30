package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.licensing.billing.UnavailableBillingGateway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Release-variant only: enforced by default; only an explicit -PforceUnlocked=true turns it off. */
class ReleaseLicensingTest {
    @Test
    fun `release enforces licensing unless forceUnlocked was passed`() {
        assertEquals(!BuildConfig.FORCE_UNLOCKED, BuildConfig.LICENSING_ENFORCED)
    }

    @Test
    fun `release uses the unavailable store unless built with -PplayBilling=true`() {
        if (BuildConfig.PLAY_BILLING) return // the Play gateway needs a real Context; see PlayBillingGatewayTest
        assertSame(UnavailableBillingGateway, BillingGateways.create { error("not needed") })
    }

    @Test
    fun `the unlock product ID is the placeholder unless one was passed`() {
        assertTrue(
            BuildConfig.UNLOCK_PRODUCT_ID == "TODO_KO_full_unlock" || BuildConfig.UNLOCK_PRODUCT_ID.matches(Regex("[a-z0-9][a-z0-9._]*")),
        )
    }
}
