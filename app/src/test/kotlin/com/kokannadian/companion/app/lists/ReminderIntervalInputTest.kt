package com.kokannadian.companion.app.lists

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The edit dialog's interval control without Compose: limits, typing, steps, frequency changes. */
class ReminderIntervalInputTest {
    @Test fun limitsMatchTheTool() {
        assertEquals(365, ReminderIntervalInput.maxFor("daily"))
        assertEquals(52, ReminderIntervalInput.maxFor("weekly"))
        assertEquals(12, ReminderIntervalInput.maxFor("monthly"))
        assertNull("weekdays never skip", ReminderIntervalInput.maxFor("weekdays"))
        assertNull(ReminderIntervalInput.maxFor("none"))
    }

    @Test fun parseAcceptsOnlyWholeNumbersInRange() {
        assertEquals(2, ReminderIntervalInput.parse("2", "weekly"))
        assertEquals(52, ReminderIntervalInput.parse(" 52 ", "weekly"))
        assertEquals(365, ReminderIntervalInput.parse("365", "daily"))
        for (bad in listOf("", "0", "53", "-1", "1.5", "two")) assertNull(bad, ReminderIntervalInput.parse(bad, "weekly"))
        assertNull(ReminderIntervalInput.parse("13", "monthly"))
        assertNull(ReminderIntervalInput.parse("2", "weekdays"))
    }

    @Test fun typingKeepsDigitsOnly() {
        assertEquals("12", ReminderIntervalInput.sanitize("1a2"))
        assertEquals("365", ReminderIntervalInput.sanitize("3650"))
        assertEquals("", ReminderIntervalInput.sanitize("-"))
    }

    @Test fun stepsClampToTheLimits() {
        assertEquals("3", ReminderIntervalInput.step("2", 1, "weekly"))
        assertEquals("1", ReminderIntervalInput.step("1", -1, "weekly"))
        assertEquals("52", ReminderIntervalInput.step("52", 1, "weekly"))
        assertEquals("12", ReminderIntervalInput.step("12", 1, "monthly"))
        assertEquals("2", ReminderIntervalInput.step("", 1, "daily")) // empty steps from 1
        assertEquals("52", ReminderIntervalInput.step("99", -1, "weekly").let { ReminderIntervalInput.step(it, 1, "weekly") })
        assertEquals("51", ReminderIntervalInput.step("99", -1, "weekly"))
    }

    @Test fun changingFrequencyKeepsTheNumberClampedToTheNewLimit() {
        assertEquals("30", ReminderIntervalInput.onFrequencyChange("30", "weekly"))
        assertEquals("52", ReminderIntervalInput.onFrequencyChange("200", "weekly"))
        assertEquals("12", ReminderIntervalInput.onFrequencyChange("20", "monthly"))
        assertEquals("2", ReminderIntervalInput.onFrequencyChange("2", "daily"))
        assertEquals("1", ReminderIntervalInput.onFrequencyChange("", "daily"))
        assertEquals("1", ReminderIntervalInput.onFrequencyChange("0", "monthly"))
        // Hidden for weekdays / none: the field keeps its text, and coming back clamps it.
        assertEquals("200", ReminderIntervalInput.onFrequencyChange("200", "weekdays"))
        assertEquals("12", ReminderIntervalInput.onFrequencyChange("200", "monthly"))
    }
}
