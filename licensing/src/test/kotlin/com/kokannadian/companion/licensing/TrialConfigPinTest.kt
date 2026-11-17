package com.kokannadian.companion.licensing

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

/**
 * Pins today's trial terms, Ko's launch decision #7 (docs/store/KO-DECISION-HOOKS.md). When Ko decides, change
 * [TrialConfig.TRIAL_DAYS] / [TrialConfig.TRIAL_MESSAGES] and update the expected values here in the same PR.
 */
class TrialConfigPinTest {
    @Test fun trialIsThreeDaysOrFiftyMessages() {
        assertEquals(3L, TrialConfig.TRIAL_DAYS)
        assertEquals(50, TrialConfig.TRIAL_MESSAGES)
    }

    @Test fun defaultLimitsAreBuiltFromTheConstants() {
        assertEquals(TrialLimits(Duration.ofDays(TrialConfig.TRIAL_DAYS), TrialConfig.TRIAL_MESSAGES), TrialConfig.DEFAULT)
        assertEquals(Duration.ofDays(3), TrialConfig.DEFAULT.duration)
        assertEquals(50, TrialConfig.DEFAULT.messages)
    }
}
