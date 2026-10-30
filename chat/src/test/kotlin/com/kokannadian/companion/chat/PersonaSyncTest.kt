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

    /** The other three companions' prompts live in docs/PERSONAS.md between BEGIN/END SYSTEM PROMPT <id> markers. */
    @Test fun rosterAssetsMatchPersonasDoc() {
        val doc = File("../docs/PERSONAS.md").readText()
        com.kokannadian.companion.core.companion.CompanionRoster.all
            .filter { it.id != com.kokannadian.companion.core.companion.CompanionRoster.MAYA }
            .forEach { p ->
                val block =
                    doc
                        .substringAfter(
                            "<!-- BEGIN SYSTEM PROMPT ${p.id} -->",
                        ).substringBefore("<!-- END SYSTEM PROMPT ${p.id} -->")
                        .trim()
                assertTrue(p.id, block.isNotEmpty() && doc.contains("<!-- END SYSTEM PROMPT ${p.id} -->"))
                assertEquals(p.id, block, File("src/main/assets/${p.personaPrompt}").readText().trim())
            }
        assertEquals("persona/system_prompt.md", com.kokannadian.companion.core.companion.CompanionRoster.default.personaPrompt)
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
