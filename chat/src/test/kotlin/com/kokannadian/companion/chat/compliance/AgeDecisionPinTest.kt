package com.kokannadian.companion.chat.compliance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Pins today's minimum age, Ko's launch decision #8 (docs/store/KO-DECISION-HOOKS.md), and that every age line in
 * the compliance and safety copy reads that one constant. If [AgeGate.ADULT_AGE] changes, update the expected
 * value and the verbatim strings here, and regenerate SAFETY.md (verify checks it matches [SafetyProtocol]).
 */
class AgeDecisionPinTest {
    private val age = AgeGate.ADULT_AGE

    @Test fun minimumAgeIsEighteen() {
        assertEquals(18, AgeGate.ADULT_AGE)
    }

    @Test fun complianceCopyStatesTheGateAge() {
        assertEquals("This app is for ages $age and over", ComplianceCopy.UNDER_AGE_TITLE)
        assertTrue(ComplianceCopy.ONBOARDING_NOTICE_LINES.contains("This app is for ages $age and over."))
    }

    @Test fun safetyProtocolAgeSectionStatesTheGateAge() {
        val body = SafetyProtocol.sections.single { it.title == "Age" }.body
        assertTrue(body, body.startsWith("The app is for ages $age and over. "))
        assertTrue(body, body.contains("If you're under $age the chat stays locked."))
    }

    /** Byte-identical to the text before the constant was shared (the literals were "18"). */
    @Test fun renderedTextIsUnchanged() {
        assertEquals("This app is for ages 18 and over", ComplianceCopy.UNDER_AGE_TITLE)
        assertEquals("This app is for ages 18 and over.", ComplianceCopy.ONBOARDING_NOTICE_LINES[2])
        assertEquals(
            "The app is for ages 18 and over. Before the first chat, you type your birth year. If you're under 18 the " +
                "chat stays locked. The app keeps only a yes/no \"adult confirmed\" flag and the date it was answered, " +
                "never your birth year, and nothing is sent anywhere.",
            SafetyProtocol.sections.single { it.title == "Age" }.body,
        )
    }

    @Test fun gateCutoffMatchesTheStatedAge() {
        val today = LocalDate.of(2026, 11, 17)
        assertEquals(AgeGate.Result.Adult, AgeGate.evaluate("${today.year - age - 1}", today))
        assertEquals(AgeGate.Result.NeedsBirthday, AgeGate.evaluate("${today.year - age}", today))
        assertEquals(AgeGate.Result.UnderAge, AgeGate.evaluate("${today.year - age + 1}", today))
    }
}
