package com.kokannadian.companion.licensing

import kotlinx.coroutines.flow.Flow
import java.time.Duration

/** What the user may do right now. */
sealed interface Entitlement {
    /** Free trial in progress. Both limits apply; whichever runs out first ends it. */
    data class Trial(
        val timeRemaining: Duration,
        val messagesRemaining: Int,
    ) : Entitlement {
        /** Whole days left, rounded up (so 2 days 1 hour shows as 3). 0 only when no time is left. */
        val daysRemaining: Long
            get() {
                val day = Duration.ofDays(1).toMillis()
                return (timeRemaining.toMillis() + day - 1) / day
            }
    }

    /**
     * The one-time full unlock has been bought. Cached locally so it works offline, for up to
     * [OfflineGrace.OFFLINE_GRACE_DAYS] since the store last confirmed it. Overrides the trial.
     */
    data object Unlocked : Entitlement

    /** Trial is over and nothing was bought. */
    data class Expired(
        val reason: ExpiryReason,
    ) : Entitlement
}

enum class ExpiryReason {
    /** The message allowance ran out (reported first when both ran out). */
    MESSAGES_USED,

    /** The trial time ran out. */
    TIME_UP,
}

/** Source of truth for [Entitlement]. */
interface EntitlementRepository {
    /** Current entitlement; re-emits when trial data, the unlock flag or (periodically) time changes. */
    val entitlement: Flow<Entitlement>

    /** Count one user-sent message against the trial. No-op once unlocked. */
    suspend fun recordMessage()

    /** Persist the latest time reading (call on app start / resume) so time spent is never lost. */
    suspend fun checkpoint()

    /**
     * Cache the purchase result: true after a verified, acknowledged purchase (each call is a fresh store confirmation
     * and restarts the [OfflineGrace] window); false if it is no longer owned.
     */
    suspend fun setUnlocked(unlocked: Boolean)
}
