package com.kokannadian.companion.core.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionRosterTest {
    @Test fun fourCompanionsWithUniqueIdsAndMayaDefault() {
        assertEquals(4, CompanionRoster.all.size)
        assertEquals(listOf("maya", "adult_woman", "young_man", "adult_man"), CompanionRoster.all.map { it.id })
        assertEquals(
            4,
            CompanionRoster.all
                .map { it.id }
                .toSet()
                .size,
        )
        assertEquals(
            4,
            CompanionRoster.all
                .map { it.personaPrompt }
                .toSet()
                .size,
        )
        assertEquals(
            4,
            CompanionRoster.all
                .map { it.defaultName }
                .toSet()
                .size,
        )
        assertEquals("maya", CompanionRoster.default.id)
        assertEquals("Maya", CompanionRoster.default.defaultName)
        assertEquals("persona/system_prompt.md", CompanionRoster.default.personaPrompt)
    }

    @Test fun voiceHintsAreTheAgreedValues() {
        assertEquals(
            mapOf("maya" to "female_bright", "adult_woman" to "female_warm", "young_man" to "male_bright", "adult_man" to "male_deep"),
            CompanionRoster.all.associate { it.id to it.voiceHint },
        )
        CompanionRoster.all.forEach { assertEquals(it.voiceHint, VoiceHints.resolve(it.voiceHint)) }
    }

    @Test fun unknownOrBlankVoiceHintMeansDefaultVoice() {
        assertNull(VoiceHints.resolve(null))
        assertNull(VoiceHints.resolve(""))
        assertNull(VoiceHints.resolve("  "))
        assertNull(VoiceHints.resolve("robot_squeaky"))
        assertEquals("male_deep", VoiceHints.resolve(" Male_Deep "))
    }

    @Test fun avatarSetFallsBackToMayaUntilArtShipsIt() {
        CompanionRoster.all.forEach { assertEquals("maya", CompanionRoster.avatarSetFor(it)) }
        val juno = CompanionRoster.byId("adult_woman")
        assertEquals("adult_woman", CompanionRoster.avatarSetFor(juno, setOf("maya", "adult_woman")))
    }

    @Test fun unknownIdFallsBackToMaya() {
        assertEquals("maya", CompanionRoster.byId(null).id)
        assertEquals("maya", CompanionRoster.byId("deleted_companion").id)
        assertNull(CompanionRoster.find("nope"))
        assertTrue(CompanionRoster.all.all { it.vibe.isNotBlank() && it.vibe.length <= 80 })
    }

    // ---- roster gate (copy audit #100): only companions with their own art are selectable ----

    @Test fun onlyMayaHasHerOwnArtAndIsSelectable() {
        assertEquals(listOf(CompanionRoster.MAYA), CompanionRoster.all.filter { it.hasOwnArt }.map { it.id })
        assertEquals(listOf(CompanionRoster.MAYA), CompanionRoster.selectable.map { it.id })
        assertEquals(CompanionRoster.default, CompanionRoster.selectable.first())
        // The other definitions are kept for when their art is approved.
        assertEquals(4, CompanionRoster.all.size)
    }

    @Test fun gatedIdsAreNotSelectableAndFallBackToMaya() {
        for (id in listOf(CompanionRoster.ADULT_WOMAN, CompanionRoster.YOUNG_MAN, CompanionRoster.ADULT_MAN)) {
            assertNull(id, CompanionRoster.findSelectable(id))
            assertEquals(id, CompanionRoster.MAYA, CompanionRoster.selectableById(id).id)
            assertEquals(id, id, CompanionRoster.byId(id).id) // the definition itself is still there
        }
        assertEquals(CompanionRoster.MAYA, CompanionRoster.findSelectable(CompanionRoster.MAYA)?.id)
        assertNull(CompanionRoster.findSelectable("nobody"))
        assertNull(CompanionRoster.findSelectable(null))
        assertEquals(CompanionRoster.MAYA, CompanionRoster.selectableById(null).id)
    }

    @Test fun everySelectableCompanionHasItsOwnBundledAvatarSet() {
        val sets = CompanionRoster.selectable.map { it.avatarSetId }
        assertEquals("one set per companion, none shared", sets.size, sets.toSet().size)
        CompanionRoster.selectable.forEach { p ->
            assertTrue(p.id, p.avatarSetId in AvatarSets.BUNDLED)
            assertEquals(p.id, p.avatarSetId, CompanionRoster.avatarSetFor(p))
            // Maya's art is only Maya's: no other id may claim her set.
            if (p.id != CompanionRoster.MAYA) assertTrue(p.id, p.avatarSetId != AvatarSets.MAYA)
        }
    }
}
