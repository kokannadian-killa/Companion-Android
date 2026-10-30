package com.kokannadian.companion.core.companion

import org.junit.Assert.assertEquals
import org.junit.Test

class AvatarSetsTest {
    @Test fun everyCompanionGetsMayasSetUntilArtShipsTheirs() {
        CompanionRoster.all.forEach { assertEquals(it.id, AvatarSets.MAYA, AvatarSets.forCompanion(it.id)) }
    }

    @Test fun unknownBlankOrNullIdFallsBackToMaya() {
        assertEquals(AvatarSets.MAYA, AvatarSets.forCompanion("no_such_companion"))
        assertEquals(AvatarSets.MAYA, AvatarSets.forCompanion(""))
        assertEquals(AvatarSets.MAYA, AvatarSets.forCompanion(null))
    }

    @Test fun aBundledSetIsUsedOnceArtShipsIt() {
        val bundled = setOf(AvatarSets.MAYA, CompanionRoster.ADULT_WOMAN)
        assertEquals(CompanionRoster.ADULT_WOMAN, AvatarSets.forCompanion(CompanionRoster.ADULT_WOMAN, bundled))
        assertEquals(AvatarSets.MAYA, AvatarSets.forCompanion(CompanionRoster.YOUNG_MAN, bundled))
        assertEquals(AvatarSets.MAYA, AvatarSets.forCompanion("unknown", bundled))
    }
}
