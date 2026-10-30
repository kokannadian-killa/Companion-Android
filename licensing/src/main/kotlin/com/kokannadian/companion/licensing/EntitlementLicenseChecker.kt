package com.kokannadian.companion.licensing

import com.kokannadian.companion.core.licensing.LicenseChecker
import com.kokannadian.companion.core.licensing.LicenseState
import kotlinx.coroutines.flow.first

/** Adapts an [EntitlementRepository] to `:core`'s [LicenseChecker]: an active trial or the unlock counts as licensed. */
class EntitlementLicenseChecker(
    private val repository: EntitlementRepository,
) : LicenseChecker {
    override suspend fun check(): LicenseState =
        when (repository.entitlement.first()) {
            is Entitlement.Trial, Entitlement.Unlocked -> LicenseState.Licensed
            is Entitlement.Expired -> LicenseState.NotLicensed
        }
}
