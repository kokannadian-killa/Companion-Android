package com.kokannadian.companion.core.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionStyleTest {
    @Test fun middleIsBalanced() {
        assertEquals(CompanionStyle(50, 50), CompanionStyle())
        assertEquals("Balanced: short, conversational replies (1-4 sentences).", CompanionStyle().lengthInstruction)
        assertEquals("Balanced: warm, with some light humour.", CompanionStyle().toneInstruction)
    }

    @Test fun eachCompanionStartsAtItsResearchDefault() {
        // research §6/§7: Maya short + playful, Juno fuller + grounded, Kai upbeat + goofy, Rowan economical + calm.
        val d = CompanionRoster.all.associate { it.id to it.defaultStyle }
        assertEquals(CompanionStyle(concise = 55, calm = 25), d[CompanionRoster.MAYA])
        assertEquals(CompanionStyle(concise = 40, calm = 55), d[CompanionRoster.ADULT_WOMAN])
        assertEquals(CompanionStyle(concise = 45, calm = 30), d[CompanionRoster.YOUNG_MAN])
        assertEquals(CompanionStyle(concise = 65, calm = 75), d[CompanionRoster.ADULT_MAN])
        val rowan = d.getValue(CompanionRoster.ADULT_MAN)
        assertTrue(d.values.all { it.calm <= rowan.calm }) // the calmest
        assertTrue(d.getValue(CompanionRoster.ADULT_WOMAN).concise < d.getValue(CompanionRoster.MAYA).concise) // fuller sentences
        // Nobody starts at an extreme: the extremes are for the user to choose.
        d.values.forEach { assertTrue(it.toString(), it.concise in 21..79 && it.calm in 21..79) }
    }

    @Test fun playfulWordingNeverMentionsFlirtingOrRomance() {
        for (v in CompanionStyle.RANGE) {
            val s = CompanionStyle(v, v)
            listOf(s.lengthInstruction, s.toneInstruction).forEach {
                assertFalse(it, Regex("(?i)flirt|roman|cute|sexy|pet name|darling|babe|love").containsMatchIn(it))
            }
        }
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
