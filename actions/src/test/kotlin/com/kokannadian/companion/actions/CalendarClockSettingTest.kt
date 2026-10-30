package com.kokannadian.companion.actions

import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

/**
 * The real graph installs the phone's 12/24-hour setting (DateFormat.is24HourFormat) into CalendarText, and it is read
 * each time, so the calendar card follows a change without a restart. A fr-CA phone still gets the English format.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class CalendarClockSettingTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val saved = Locale.getDefault()

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        Locale.setDefault(Locale.CANADA_FRENCH)
    }

    @After fun tearDown() {
        ActionsGraph.resetForTests()
        Locale.setDefault(saved)
    }

    private fun summary(): String {
        val start = LocalDate.now().plusDays(5).atTime(15, 0)
        return ActionsGraph
            .get(app)
            .tools
            .single { it.name == ToolNames.ADD_CALENDAR_EVENT }
            .approvalSummary("""{"title":"Dentist","start":"$start"}""")
    }

    @Test fun cardFollowsThePhones24HourSetting() {
        Settings.System.putString(app.contentResolver, Settings.System.TIME_12_24, "24")
        val s24 = summary()
        assertTrue(CalendarText.is24HourClock())
        assertTrue(s24, s24.endsWith("filled in for 15:00 on " + dayText()))

        Settings.System.putString(app.contentResolver, Settings.System.TIME_12_24, "12")
        assertFalse(CalendarText.is24HourClock())
        val s12 = summary()
        assertEquals("open your calendar with \"Dentist\" filled in for 3:00 PM on " + dayText(), s12)
    }

    @Test fun resetForTestsPutsThe12HourDefaultBack() {
        Settings.System.putString(app.contentResolver, Settings.System.TIME_12_24, "24")
        summary()
        ActionsGraph.resetForTests()
        assertFalse(CalendarText.is24HourClock())
    }

    private fun dayText(): String {
        val d = LocalDate.now().plusDays(5)
        val pattern = if (d.year == LocalDate.now().year) "EEE, MMM d" else "EEE, MMM d, yyyy"
        return d.format(
            java.time.format.DateTimeFormatter
                .ofPattern(pattern, Locale.US),
        )
    }
}
