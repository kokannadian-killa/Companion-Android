package com.kokannadian.companion.licensing

import com.kokannadian.companion.core.licensing.LicenseChecker
import com.kokannadian.companion.core.licensing.LicenseState

/** Debug/sideload stub: always licensed. Store & Licensing team replaces with Play Billing / store licence check. */
class DebugLicenseChecker : LicenseChecker {
    override suspend fun check(): LicenseState = LicenseState.Licensed
}
