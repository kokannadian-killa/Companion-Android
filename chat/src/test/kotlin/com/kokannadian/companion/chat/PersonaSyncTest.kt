package com.kokannadian.companion.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** persona/persona.md (human-edited) and the bundled asset must stay in sync: run scripts/sync_persona.sh. */
class PersonaSyncTest {
    @Test fun assetMatchesPersonaSheet() {
        val sheet = File("../persona/persona.md").readText()
        val block = sheet.substringAfter("<!-- BEGIN SYSTEM PROMPT -->").substringBefore("<!-- END SYSTEM PROMPT -->").trim()
        val asset = File("src/main/assets/persona/system_prompt.md").readText().trim()
        assertEquals(block, asset)
        assertTrue(asset.contains("{{companion_name}}"))
        val rendered = PersonaPrompt.render(asset, userName = "Ko")
        assertFalse(rendered.contains("{{"))
        assertTrue(rendered.startsWith("You are Maya,"))
        assertTrue(PersonaPrompt.render(asset, "Ava").startsWith("You are Ava,"))
    }

    @Test fun companionNameValidation() {
        assertEquals("Maya", PersonaPrompt.DEFAULT_COMPANION_NAME)
        assertEquals("Ava Rose", PersonaPrompt.validateName("  Ava   Rose "))
        assertEquals("Zoë", PersonaPrompt.validateName("Zoë"))
        assertNull(PersonaPrompt.validateName(""))
        assertNull(PersonaPrompt.validateName("{{user_name}}"))
        assertNull(PersonaPrompt.validateName("x".repeat(25)))
        assertNull(PersonaPrompt.validateName("Sexy"))
        assertEquals("Maya", PersonaPrompt.sanitizeName("<script>"))
    }
}
