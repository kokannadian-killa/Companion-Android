package com.kokannadian.companion.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionClaimsTest {
    @Test fun completedActionsAreClaims() {
        listOf(
            "Done! I've set your alarm for 6.",
            "I set it for 6 AM.",
            "I’ve added the dentist to your calendar.",
            "Your reminder is set for tomorrow.",
            "The timer's running.",
            "Your alarm has been set.",
            "All set, see you at 6.",
            "Consider it handled.",
            "Dentist is on your calendar for Friday.",
        ).forEach { assertTrue(it, ActionClaims.claimsDone(it)) }
    }

    @Test fun questionsPlansAndFailuresAreNotClaims() {
        listOf(
            "Want me to set an alarm for 6:00 AM? Tap Allow and I'll set it.",
            "Should I set that for 6?",
            "What time should I set the alarm for?",
            "I'll set it as soon as you tap Allow.",
            "Hmm, I couldn't set that alarm. Want to try again?",
            "I haven't actually done that yet.",
            "Okay, nothing changed. Just say if you want it later.",
            "Want me to put a reminder on Friday?",
            "Hey you! What's up?",
        ).forEach { assertFalse(it, ActionClaims.claimsDone(it)) }
    }
}
