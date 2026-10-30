package com.kokannadian.companion.app.licensing

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.R
import com.kokannadian.companion.licensing.paywall.paywallTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import com.kokannadian.companion.licensing.R as LicensingR

/** Settings › "Unlock …" showed a literal "Unlock {{app_name}}"; the title now uses the real app name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaywallTitleTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun titleUsesTheAppNameNotAPlaceholder() {
        val title = paywallTitle(app)
        assertEquals("Unlock ${app.getString(R.string.app_name)}", title)
        assertFalse(title, title.contains("{{") || title.contains("%"))
    }

    @Test fun priceShownWhileLoadingIsNotAPlaceholder() {
        assertFalse(app.getString(LicensingR.string.paywall_price_placeholder).contains("{{"))
    }

    @Test fun settingsAndPaywallBothUsePaywallTitle() {
        val settings = File("src/main/kotlin/com/kokannadian/companion/app/settings/SettingsScreen.kt").readText()
        assertTrue(settings.contains("SettingsEntry(paywallTitle(), unlockSubtitle(entitlement), onUnlock)"))
        assertFalse(settings.contains("paywall_title"))
        val paywall = File("../licensing/src/main/kotlin/com/kokannadian/companion/licensing/paywall/PaywallScreen.kt").readText()
        assertTrue(paywall.contains("text = paywallTitle(),"))
        assertFalse(paywall.contains("R.string.paywall_title"))
    }
}
