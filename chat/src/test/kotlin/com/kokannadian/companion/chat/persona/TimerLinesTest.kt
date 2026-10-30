package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/** Maya's timer lines say "a 10-minute timer" (hyphenated, singular unit), never "a 10 minutes timer". */
class TimerLinesTest {
    private val lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US)
    private val bad = Regex("\\d+ (seconds?|minutes?|hours?) timer")

    /** success() takes the tool's ok result (persona lines are keyed to its ToolOutcome, feature/chat-native). */
    private val started = ToolResultSamples.ok(ToolNames.START_TIMER)

    @Test fun confirmPromptUsesTheAdjectiveForm() {
        assertEquals(
            "Want me to start a 10-minute timer for pasta? Tap Allow.",
            lines.confirmPrompt(ToolNames.START_TIMER, """{"seconds":600,"label":"pasta"}"""),
        )
        assertEquals("Want me to start a 1-minute timer? Tap Allow.", lines.confirmPrompt(ToolNames.START_TIMER, """{"seconds":60}"""))
        assertEquals("Want me to start a 90-second timer? Tap Allow.", lines.confirmPrompt(ToolNames.START_TIMER, """{"seconds":90}"""))
        assertEquals("Want me to start a 2-hour timer? Tap Allow.", lines.confirmPrompt(ToolNames.START_TIMER, """{"seconds":7200}"""))
    }

    @Test fun successLinesNeverSayMinutesTimer() {
        // Screenshot 02 (#91) read "Started a 10 minutes timer for pasta."
        val all =
            (0 until 6).flatMap { v ->
                listOf(true, false).map {
                    lines.success(ToolNames.START_TIMER, """{"seconds":600,"label":"pasta"}""", started, v, flirty = it)
                }
            }
        assertTrue(all.toString(), "Started a 10-minute timer for pasta." in all)
        for (secs in listOf(1, 60, 90, 600, 3600, 5400, 7200, 3661)) {
            for (v in 0 until 6) {
                for (f in listOf(true, false)) {
                    val l = lines.success(ToolNames.START_TIMER, """{"seconds":$secs}""", started, v, flirty = f)
                    assertFalse(l, bad.containsMatchIn(l))
                }
            }
            val p = lines.confirmPrompt(ToolNames.START_TIMER, """{"seconds":$secs}""")
            assertFalse(p, bad.containsMatchIn(p))
        }
        // The noun form stays plural where it's grammatical.
        assertTrue(all.toString(), all.any { "10 minutes" in it })
    }
}
