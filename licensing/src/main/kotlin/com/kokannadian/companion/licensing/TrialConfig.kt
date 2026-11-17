package com.kokannadian.companion.licensing

import java.time.Duration

/**
 * The trial limits, in one place. The trial ends after [TRIAL_DAYS] days or [TRIAL_MESSAGES] messages,
 * whichever comes first (docs/STORE.md, decision 8: "3 days or ~50 messages, full features").
 *
 * PENDING Ko's final choice: change these two constants only; nothing else hard-codes the numbers.
 */
object TrialConfig {
    // Ko's launch decision #7, the trial terms (docs/store/KO-DECISION-SHEET.md, docs/store/KO-DECISION-HOOKS.md).

    /** Calendar days of trial, counted from first launch (see [TrialAccounting] for how time is measured). */
    const val TRIAL_DAYS: Long = 3

    /** User-sent chat messages allowed during the trial. */
    const val TRIAL_MESSAGES: Int = 50

    /** The limits used by default by [TrialEntitlementRepository]. */
    val DEFAULT: TrialLimits = TrialLimits(duration = Duration.ofDays(TRIAL_DAYS), messages = TRIAL_MESSAGES)
}

/** Trial limits as values, so tests can use small numbers. Production code uses [TrialConfig.DEFAULT]. */
data class TrialLimits(
    val duration: Duration,
    val messages: Int,
) {
    init {
        require(!duration.isNegative && !duration.isZero) { "Trial duration must be positive" }
        require(messages > 0) { "Trial message limit must be positive" }
    }
}
