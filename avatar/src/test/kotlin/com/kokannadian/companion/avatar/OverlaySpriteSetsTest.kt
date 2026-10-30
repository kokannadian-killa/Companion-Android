package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class OverlaySpriteSetsTest {
    @Test fun unknownIdsGetMayasSet() {
        assertSame(OverlaySpriteSets.MAYA, OverlaySpriteSets.forCompanion("no_such_companion"))
        assertSame(OverlaySpriteSets.MAYA, OverlaySpriteSets.forCompanion(null))
        assertSame(OverlaySpriteSets.MAYA, OverlaySpriteSets.forSet("no_such_set"))
        assertSame(OverlaySpriteSets.MAYA, OverlaySpriteSets.forSet(null))
    }

    @Test fun everyRosterCompanionResolvesToARegisteredSet() {
        CompanionRoster.all.forEach { assertSame(OverlaySpriteSets.MAYA, OverlaySpriteSets.forCompanion(it.id)) }
    }

    @Test fun mayasSetIsTheOverlayClips() {
        val m = OverlaySpriteSets.MAYA
        assertEquals(AvatarSets.MAYA, m.id)
        AvatarState.entries.forEach { assertSame(OverlaySprites.forState(it), m.forState(it)) }
        assertSame(OverlaySprites.TAP, m.tap)
        assertSame(OverlaySprites.TURN_TO_RIGHT, m.turnToRight)
        assertSame(OverlaySprites.TURN_TO_LEFT, m.turnToLeft)
        assertEquals(setOf(AvatarSets.MAYA), OverlaySpriteSets.ids)
    }
}
