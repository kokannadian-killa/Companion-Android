package com.kokannadian.companion.licensing

import java.time.Duration

/**
 * How long a bought unlock keeps working without the store confirming it again (docs/PLAN.md M4, docs/STORE.md
 * "Licence-check approach per store": checks sit behind `:licensing` "with an offline grace period").
 *
 * Every successful store check ([com.kokannadian.companion.licensing.billing.UnlockCoordinator]: purchase, restore on
 * start/resume, a reconnect, a finished acknowledgement) calls [EntitlementRepository.setUnlocked] with `true`, which
 * stamps the time of that confirmation. While the store can't be reached the cached unlock stays valid for
 * [OFFLINE_GRACE_DAYS]; after that the app falls back to the trial rules (in practice "trial ended", because the grace
 * window is longer than the trial) until the store confirms the purchase again ("Restore purchase", or the automatic
 * check on the next resume). Nothing is deleted: the purchase comes back as soon as the store answers.
 *
 * Time is measured on the same trusted clock as the trial ([TrialAccounting]: monotonic time within a boot, and only
 * forward wall time across reboots), so setting the clock back can't stretch the window.
 *
 * Only matters when licensing is enforced. Debug and tester builds use [AlwaysUnlockedEntitlementRepository]
 * (docs/qa/KNOWN-ISSUES.md K13), which never looks at this.
 *
 * PENDING Lead / Ko: 14 days is a proposed default, not a decided policy. Change [OFFLINE_GRACE_DAYS] only.
 */
object OfflineGrace {
    /** Days a cached unlock stays valid after the last store confirmation. */
    const val OFFLINE_GRACE_DAYS: Long = 14

    /** The window used by default by [TrialEntitlementRepository]. */
    val DEFAULT: Duration = Duration.ofDays(OFFLINE_GRACE_DAYS)
}
