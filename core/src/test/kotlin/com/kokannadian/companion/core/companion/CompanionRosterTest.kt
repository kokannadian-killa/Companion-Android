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
}
