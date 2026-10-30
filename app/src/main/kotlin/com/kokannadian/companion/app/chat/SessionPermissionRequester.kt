package com.kokannadian.companion.app.chat

import com.kokannadian.companion.app.onboarding.StubPermissionRequester
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus

/**
 * The [PermissionRequester] the process-wide [ChatSession]'s ChatController is constructed with. It forwards to
 * the requester of the activity currently showing chat (MainActivity / ChatActivity own theirs as a field, so any
 * ActivityResult launcher registers before STARTED) and reports UNKNOWN while none is attached.
 */
class SessionPermissionRequester : PermissionRequester {
    @Volatile private var target: PermissionRequester? = null

    fun attach(requester: PermissionRequester) {
        target = requester
    }

    fun detach(requester: PermissionRequester) {
        if (target === requester) target = null
    }

    /**
     * True once a real requester is attached. While only [StubPermissionRequester] is wired, the chat screen keeps
     * asking Android itself (its own ActivityResult launchers) so the first test APK still gets permissions.
     */
    val isReal: Boolean get() = target.let { it != null && it !is StubPermissionRequester }

    override fun status(permission: CompanionPermission): PermissionStatus = target?.status(permission) ?: PermissionStatus.UNKNOWN

    override suspend fun request(permission: CompanionPermission): PermissionStatus =
        target?.request(permission) ?: PermissionStatus.UNKNOWN
}
