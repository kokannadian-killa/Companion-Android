package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Current-time stamping and the shared phone-action tool rule: present for every companion and
 * both flirting settings, and compact enough for the 4096-token on-device context.
 */
class PersonaPromptContextTest {
    private fun template(p: CompanionProfile) = File("src/main/assets/${p.personaPrompt}").readText().trim()

    private val clock: Clock =
        Clock.fixed(
            LocalDateTime.of(2026, 11, 16, 12, 0).atZone(ZoneId.of("America/Regina")).toInstant(),
            ZoneId.of("America/Regina"),
        )

    @Test
    fun nowContextIncludesWeekdayDateTimeAndZone() {
        val text = PersonaPrompt.nowContext(clock)
        assertTrue(text.startsWith("## Current time\n"))
        assertTrue(text, text.contains("Monday, 16 November 2026, 12:00"))
        assertTrue(text, text.contains("America/Regina"))
        val stamped = PersonaPrompt.withCurrentTime("You are Maya.", clock)
        assertTrue(stamped.startsWith("You are Maya."))
        assertTrue(stamped.contains(text))
    }

    @Test
    fun toolUseRuleIsOnEveryCompanionPromptWithEitherFlirtingSetting() {
        CompanionRoster.all.forEach { p ->
            for (flirt in listOf(false, true)) {
                val prompt =
                    PersonaPrompt.compose(
                        template(p),
                        p.defaultName,
                        p.defaultName,
                        p.defaultStyle,
                        flirt,
                    )
                val where = "${p.id} flirting=$flirt"
                assertTrue(where, prompt.contains(PersonaPrompt.TOOL_USE_SECTION))
                assertTrue(where, prompt.contains("## Phone actions"))
                assertTrue(where, prompt.contains("emit a <tool_call>"))
                assertTrue(where, prompt.contains("Never claim in ordinary chat"))
                assertTrue(where, prompt.contains("Reminders and calendar events are not alarms"))
                assertTrue(where, prompt.contains("25-minute countdown is 1500"))
                assertTrue(where, prompt.contains("Repeating reminders must set repeat"))
                if (flirt) {
                    assertTrue(where, prompt.contains(PersonaPrompt.FLIRTING_ON))
                    assertTrue(where, prompt.contains(PersonaPrompt.VALENTINE_NOT_CRISIS))
                    assertTrue(
                        where,
                        prompt.indexOf("## Phone actions") < prompt.indexOf(PersonaPrompt.VALENTINE_NOT_CRISIS),
                    )
                }
                assertTrue(where, prompt.contains("\"name\":\"set_reminder\""))
                assertTrue(where, prompt.contains("\"name\":\"start_timer\""))
                assertTrue(where, prompt.indexOf("## User settings") < prompt.indexOf("## Phone actions"))
                assertFalse("$where leaked into the template", template(p).contains("## Phone actions"))
            }
        }
    }

    @Test
    fun templatesStayWithinTheSixThousandCharacterCap() {
        CompanionRoster.all.forEach { p ->
            val size = template(p).length
            assertTrue("${p.id}: $size", size <= 6000)
        }
    }

    @Test
    fun composedPromptWithCurrentTimeStaysCompactForCtx4096() {
        // ~4 chars a token; leave room for the <tools> block and one user turn in 4096.
        CompanionRoster.all.forEach { p ->
            for (flirt in listOf(false, true)) {
                val composed =
                    PersonaPrompt.withCurrentTime(
                        PersonaPrompt.compose(
                            template(p),
                            p.defaultName,
                            p.defaultName,
                            p.defaultStyle,
                            flirt,
                        ),
                        clock,
                    )
                val where = "${p.id} flirting=$flirt: ${composed.length}"
                assertTrue(where, composed.length <= 9000)
                assertTrue(where, composed.contains("## Current time"))
                assertTrue(where, composed.contains("Monday, 16 November 2026, 12:00"))
            }
        }
    }
}
