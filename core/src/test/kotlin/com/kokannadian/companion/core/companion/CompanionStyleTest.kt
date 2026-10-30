package com.kokannadian.companion.core.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionStyleTest {
    @Test fun defaultsToTheCompanionsNaturalStyle() {
        assertEquals(CompanionStyle(50, 50), CompanionStyle())
        assertTrue(CompanionStyle().lengthInstruction.startsWith("Balanced"))
        assertTrue(CompanionStyle().toneInstruction.startsWith("Your natural mix"))
    }

    @Test fun slidersPickDifferentInstructionsAtTheEnds() {
        assertTrue(CompanionStyle(concise = 0).lengthInstruction.startsWith("Be chatty"))
        assertTrue(CompanionStyle(concise = 100).lengthInstruction.startsWith("Be concise"))
        assertTrue(CompanionStyle(calm = 0).toneInstruction.startsWith("Be extra playful"))
        assertTrue(CompanionStyle(calm = 100).toneInstruction.startsWith("Be calm"))
        assertNotEquals(CompanionStyle(concise = 30).lengthInstruction, CompanionStyle(concise = 70).lengthInstruction)
    }

    @Test fun outOfRangeIsRejectedOrClamped() {
        assertThrows(IllegalArgumentException::class.java) { CompanionStyle(concise = 101) }
        assertThrows(IllegalArgumentException::class.java) { CompanionStyle(calm = -1) }
        assertEquals(CompanionStyle(100, 0), CompanionStyle.of(400, -3))
    }
}
