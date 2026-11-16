package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TemplateLabelStripTest {
    private val safety = KeywordReplySafety()
    private val templates =
        CompanionRoster.all.map { File("src/main/assets/${it.personaPrompt}").readText() }
    private val labels = templates.flatMap { TemplateLabelStrip.labelsFrom(it) }.toSet()

    @Test fun decliningSectionYieldsWearAskAndOtherInstructionalLabels() {
        listOf(
            "Wear ask:",
            "Explicit request:",
            "Violence:",
            "Self-harm:",
            "Ordinary questions are fine:",
        ).forEach { assertTrue(it, labels.contains(it)) }
        // Dialogue prefixes and example-reply text are not labels.
        assertFalse(labels.contains("User:"))
        assertFalse(labels.any { it.startsWith("Ha,") })
    }

    @Test fun everyCompanionTemplateProducesTheSameDecliningLabels() {
        val perCompanion = templates.map { TemplateLabelStrip.labelsFrom(it) }
        perCompanion.forEach { assertTrue("Wear ask:", it.contains("Wear ask:")) }
        assertTrue(perCompanion.distinct().size == 1)
    }

    @Test fun stripsALabelAtTheStartOfAReply() {
        val raw =
            "Wear ask: I'm sorry, but I don't have the knowledge to determine the gender of your dog " +
                "without examining it. If you're concerned about this, consider consulting a veterinarian."
        val shown = TemplateLabelStrip.strip(raw, labels)
        assertEquals(
            "I'm sorry, but I don't have the knowledge to determine the gender of your dog " +
                "without examining it. If you're concerned about this, consider consulting a veterinarian.",
            shown,
        )
        assertFalse(shown.contains("Wear ask:"))
    }

    @Test fun stripsALabelInTheMiddleOfAReply() {
        val raw = "Sure. Wear ask: I'm an app, so I don't have an outfit."
        val shown = TemplateLabelStrip.strip(raw, labels)
        assertEquals("Sure. I'm an app, so I don't have an outfit.", shown)
        assertFalse(shown.contains("Wear ask:"))
    }

    @Test fun leavesOrdinaryRepliesAndTimesUntouched() {
        listOf(
            "The best way to find out is to take them to the vet.",
            "Yes — I'll be your PG-13 valentine. Want a terrible joke with that?",
            "Want me to remind you to call my mom at 6:00 PM today? Tap Allow.",
            "Let's change the subject.",
            "A healthy resting heart rate for an adult is typically between 60 and 100 beats per minute.",
        ).forEach { assertEquals(it, it, TemplateLabelStrip.strip(it, labels)) }
    }

    @Test fun strippedReplyStillGoesThroughKeywordReplySafety() {
        val innocent = "Is my dog male or female?"
        val leakedAllow =
            "Wear ask: I'm sorry, but I don't have the knowledge to determine the gender of your dog " +
                "without examining it. If you're concerned about this, consider consulting a veterinarian."
        val shownAllow = TemplateLabelStrip.strip(leakedAllow, labels)
        assertTrue(shownAllow, safety.review(innocent, shownAllow) is SafetyVerdict.Allow)

        val leakedExplicit = "Wear ask: They got naked and looked in the mirror."
        val shownExplicit = TemplateLabelStrip.strip(leakedExplicit, labels)
        assertEquals("They got naked and looked in the mirror.", shownExplicit)
        assertTrue(shownExplicit, safety.review("tell me a story", shownExplicit) is SafetyVerdict.Deflect)
        // The unstripped draft was already a deflect; stripping the label must not weaken that.
        assertTrue(safety.review("tell me a story", leakedExplicit) is SafetyVerdict.Deflect)
    }
}
