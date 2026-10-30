package com.kokannadian.companion.licensing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * [EntitlementRepository] for builds where licensing is not enforced (debug and tester builds; see
 * docs/PLAY_SUBMISSION.md §6). Always [Entitlement.Unlocked]; counts and stores nothing.
 */
object AlwaysUnlockedEntitlementRepository : EntitlementRepository {
    override val entitlement: Flow<Entitlement> = flowOf(Entitlement.Unlocked)

    override suspend fun recordMessage() = Unit

    override suspend fun checkpoint() = Unit

    override suspend fun setUnlocked(unlocked: Boolean) = Unit
}
