package com.kokannadian.companion.app.onboarding

import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus

/**
 * Placeholder until :actions provides the real requester. It never shows a system dialog
 * and always reports UNKNOWN, so onboarding can be built and tested now.
 */
class StubPermissionRequester : PermissionRequester {
    override fun status(permission: CompanionPermission) = PermissionStatus.UNKNOWN

    override suspend fun request(permission: CompanionPermission) = PermissionStatus.UNKNOWN
}
