package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    /** Roster gate: every companion the user can pick has its own registered set, and its strips are in the APK. */
    @Test fun everySelectableCompanionHasItsOwnSpriteSet() {
        val sets = CompanionRoster.selectable.map { OverlaySpriteSets.forCompanion(it.id) }
        assertEquals("no set reused for another id", sets.size, sets.map { it.id }.toSet().size)
        CompanionRoster.selectable.zip(sets).forEach { (p, set) ->
            assertTrue(p.id, set.id in OverlaySpriteSets.ids)
            assertEquals(p.id, p.avatarSetId, set.id) // its own set, not a fallback to Maya's
            val clips = AvatarState.entries.map(set::forState) + listOf(set.tap, set.turnToLeft, set.turnToRight)
            clips.forEach { clip ->
                val f = File("src/main/assets", clip.strip.asset)
                assertTrue("${p.id}: missing ${f.path}", f.isFile && f.length() > 0)
            }
        }
    }
}
