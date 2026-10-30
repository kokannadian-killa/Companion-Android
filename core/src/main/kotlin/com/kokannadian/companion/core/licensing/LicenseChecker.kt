package com.kokannadian.companion.core.licensing

sealed interface LicenseState {
    data object Licensed : LicenseState

    data object NotLicensed : LicenseState

    data class Unknown(
        val reason: String,
    ) : LicenseState
}

interface LicenseChecker {
    suspend fun check(): LicenseState
}
