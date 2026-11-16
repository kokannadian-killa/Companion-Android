package com.kokannadian.companion.licensing

import java.time.Duration

/**
 * Persisted trial state. All times are millis. A null [startWallMillis] means the trial has not started yet.
 *
 * @property startWallMillis wall-clock time of the first [TrialAccounting.advance] (informational only;
 *   it is never used to compute time remaining, so moving the clock cannot shrink or grow the trial).
 * @property maxWallSeenMillis highest wall-clock time ever seen. Never decreases.
 * @property consumedMillis trial time used so far. Never decreases.
 * @property lastElapsedMillis `elapsedRealtime` at the last checkpoint.
 * @property lastBootCount boot counter at the last checkpoint, or null if unknown.
 * @property messagesUsed user messages counted against the trial. Never decreases.
 * @property unlocked cached result of the last successful purchase check.
 * @property unlockVerifiedAtMillis [consumedMillis] reading when the store last confirmed the unlock (see
 *   [OfflineGrace]). Null if never stamped (state written before the grace window existed): read as 0.
 */
data class TrialState(
    val startWallMillis: Long? = null,
    val maxWallSeenMillis: Long = 0,
    val consumedMillis: Long = 0,
    val lastElapsedMillis: Long = 0,
    val lastBootCount: Int? = null,
    val messagesUsed: Int = 0,
    val unlocked: Boolean = false,
    val unlockVerifiedAtMillis: Long? = null,
)

/**
 * Pure trial bookkeeping (no I/O), so every rule here is unit-tested.
 *
 * ## How time is counted (clock-rollback tolerance)
 * Trial time is the sum of trusted intervals between checkpoints, stored as [TrialState.consumedMillis]:
 *
 * - **Same boot** (boot count unchanged and `elapsedRealtime` did not go down): the interval is the
 *   `elapsedRealtime` delta. This is monotonic, so changing the wall clock while the device is on has no effect
 *   in either direction.
 * - **After a reboot** (or when the boot count is unknown and `elapsedRealtime` went down), the monotonic clock
 *   has reset, so the only measure of the time the device was off is the wall clock. The interval is
 *   `max(0, wall - maxWallSeen)`: it is measured from the **highest wall time ever seen**, never from the last
 *   (possibly rolled-back) reading, and never negative.
 *
 * [TrialState.maxWallSeenMillis] only goes up. So if the clock is set back, wall-based intervals are zero until real
 * time passes the old maximum again: the trial can pause while the clock is behind, but it is **never extended**,
 * because consumed time and the message count only ever increase.
 *
 * ## Policy choices (for Ko / the lead)
 * - A large rollback does **not** end the trial outright. It cannot gain the user anything (see above), and ending it
 *   would punish someone who corrects a clock that was set in the future by mistake.
 * - Setting the clock *forward* and rebooting does use up trial time. That only hurts the person doing it.
 * - Clearing app data or reinstalling resets the trial; stopping that needs a server or Play Integrity, which is out
 *   of scope (docs/STORE.md accepts client-side checks as a piracy risk).
 */
object TrialAccounting {
    /** Returns [state] with the time since the last checkpoint added. Starts the trial on first call. */
    fun advance(
        state: TrialState,
        now: TimeSample,
    ): TrialState {
        if (state.startWallMillis == null) {
            return state.copy(
                startWallMillis = now.wallMillis,
                maxWallSeenMillis = now.wallMillis,
                consumedMillis = 0,
                lastElapsedMillis = now.elapsedRealtimeMillis,
                lastBootCount = now.bootCount,
            )
        }
        val sameBoot =
            now.elapsedRealtimeMillis >= state.lastElapsedMillis &&
                (now.bootCount == null || state.lastBootCount == null || now.bootCount == state.lastBootCount)
        val interval =
            if (sameBoot) {
                now.elapsedRealtimeMillis - state.lastElapsedMillis
            } else {
                (now.wallMillis - state.maxWallSeenMillis).coerceAtLeast(0)
            }
        return state.copy(
            maxWallSeenMillis = maxOf(state.maxWallSeenMillis, now.wallMillis),
            consumedMillis = state.consumedMillis + interval,
            lastElapsedMillis = now.elapsedRealtimeMillis,
            lastBootCount = now.bootCount,
        )
    }

    /** Counts one message. */
    fun recordMessage(state: TrialState): TrialState = state.copy(messagesUsed = state.messagesUsed + 1)

    /**
     * Caches a store result. `true` (the store just confirmed the purchase) also stamps the confirmation time used by
     * the offline grace window; `false` (no longer owned, e.g. refunded) clears it.
     */
    fun setUnlocked(
        state: TrialState,
        unlocked: Boolean,
    ): TrialState = state.copy(unlocked = unlocked, unlockVerifiedAtMillis = if (unlocked) state.consumedMillis else null)

    /** True if [state] (already advanced to "now") is unlocked and the last store confirmation is within [offlineGrace]. */
    fun unlockValid(
        state: TrialState,
        offlineGrace: Duration = OfflineGrace.DEFAULT,
    ): Boolean = state.unlocked && state.consumedMillis - (state.unlockVerifiedAtMillis ?: 0) <= offlineGrace.toMillis()

    /**
     * The entitlement for [state] (already advanced to "now"). A cached unlock wins over everything while it is within
     * [offlineGrace] of the last store confirmation ([OfflineGrace]); after that the trial rules apply again until the
     * store confirms the purchase.
     */
    fun evaluate(
        state: TrialState,
        limits: TrialLimits,
        offlineGrace: Duration = OfflineGrace.DEFAULT,
    ): Entitlement {
        if (unlockValid(state, offlineGrace)) return Entitlement.Unlocked
        val messagesLeft = limits.messages - state.messagesUsed
        val timeLeft = limits.duration.toMillis() - state.consumedMillis
        return when {
            messagesLeft <= 0 -> Entitlement.Expired(ExpiryReason.MESSAGES_USED)
            timeLeft <= 0 -> Entitlement.Expired(ExpiryReason.TIME_UP)
            else -> Entitlement.Trial(timeRemaining = Duration.ofMillis(timeLeft), messagesRemaining = messagesLeft)
        }
    }
}
