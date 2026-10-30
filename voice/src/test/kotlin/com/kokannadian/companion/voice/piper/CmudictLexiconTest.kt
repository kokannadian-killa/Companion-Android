package com.kokannadian.companion.voice.piper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.StringWriter

class CmudictLexiconTest {
    @Test fun convertsStressAndReducedVowels() {
        assertEquals("maya" to "m ˈ a ɪ ə", CmudictLexicon.convertLine("maya M AY1 AH0"))
        assertEquals("church" to "t ʃ ˈ ɜ ː t ʃ", CmudictLexicon.convertLine("church CH ER1 CH"))
        assertEquals("butter" to "b ˈ ʌ t ɚ", CmudictLexicon.convertLine("butter B AH1 T ER0"))
    }

    @Test fun skipsCommentsBlanksAndUnknownPhones() {
        assertNull(CmudictLexicon.convertLine(";;; hi # comment"))
        assertNull(CmudictLexicon.convertLine("   "))
        assertNull(CmudictLexicon.convertLine("bad XX1"))
        assertEquals("ok", CmudictLexicon.convertLine("ok OW2 K EY1 # trailing note")?.first)
    }

    @Test fun keepsTheFirstPronunciation() {
        val out = StringWriter()
        val n = CmudictLexicon.build(FAKE_CMUDICT.reader().buffered(), out)
        assertEquals(2, n)
        assertEquals(listOf("hello || h ə l ˈ o ʊ", "world || w ˈ ɜ ː l d"), out.toString().lines().filter { "||" in it })
    }
}
