package com.kokannadian.companion.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** persona/persona.md (human-edited) and the bundled asset must stay in sync: run scripts/sync_persona.sh. */
class PersonaSyncTest {
    @Test fun assetMatchesPersonaSheet() {
        val sheet = File("../persona/persona.md").readText()
        val block = sheet.substringAfter("<!-- BEGIN SYSTEM PROMPT -->").substringBefore("<!-- END SYSTEM PROMPT -->").trim()
        val asset = File("src/main/assets/persona/system_prompt.md").readText().trim()
        assertEquals(block, asset)
        val rendered = PersonaPrompt.render(asset, "Mira", "Ko")
        assertFalse(rendered.contains("{{"))
    }
}
