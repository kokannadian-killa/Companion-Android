package com.kokannadian.companion.core.intent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandNegationTest {
    @Test
    fun `declined requests include typo dont, stop reminding, and never mind`() {
        listOf(
            "don't remind me to water the cactus tonight",
            "do not remind me about the oil change",
            "dont remind me to email the landlord",
            "never remind me to check the attic",
            "no need to remind me about the potluck",
            "stop reminding me about the library fine",
            "quit reminding me to stretch at lunch",
            "never mind",
            "never mind, I don't need a reminder for the dry cleaning",
            "please don't set a reminder for the meeting",
            "do not set an alarm for 5 am",
        ).forEach { assertTrue(it, CommandNegation.isDeclined(it)) }
    }

    @Test
    fun `real reminder phrasing with a negation word is not declined`() {
        listOf(
            "remind me not to forget the casserole",
            "don't forget to remind me to submit the timesheet at 4",
            "I don't want to forget to call the clinic at 3",
            "don't let me forget to put the bins out at 7",
        ).forEach { assertFalse(it, CommandNegation.isDeclined(it)) }
    }

    @Test
    fun `explicit cancel forms are not declined`() {
        listOf(
            "cancel my reminder to water the cactus",
            "delete the casserole reminder",
            "stop the timesheet reminder",
            "remove the reminder about the potluck",
            "stop my reminder to submit the timesheet",
        ).forEach { assertFalse(it, CommandNegation.isDeclined(it)) }
    }
}
