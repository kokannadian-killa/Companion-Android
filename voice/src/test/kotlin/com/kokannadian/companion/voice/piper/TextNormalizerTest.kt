package com.kokannadian.companion.voice.piper

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {
    private fun n(s: String) = TextNormalizer.normalize(s)

    @Test fun spellsNumbers() {
        assertEquals("I have twenty one ideas.", n("I have 21 ideas."))
        assertEquals("one thousand two hundred thirty four steps", n("1,234 steps"))
        assertEquals("zero", n("0"))
        assertEquals("three million", n("3000000"))
    }

    @Test fun timesMoneyPercentDecimals() {
        assertEquals("Call Mom at five thirty", n("Call Mom at 5:30"))
        assertEquals("at nine o'clock", n("at 9:00"))
        assertEquals("at seven oh five", n("at 7:05"))
        assertEquals("three dollars and fifty cents", n("$3.50"))
        assertEquals("one dollar", n("$1"))
        assertEquals("fifty percent", n("50%"))
        assertEquals("two point five km", n("2.5km"))
        assertEquals("you and me", n("you & me"))
    }

    @Test fun leavesWordsAlone() {
        assertEquals("Good morning, sunshine!", n("Good morning, sunshine!"))
    }
}
