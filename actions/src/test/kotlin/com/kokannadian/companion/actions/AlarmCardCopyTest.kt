package com.kokannadian.companion.actions

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.reminders.ToolCopy
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.LocalDateTime
import java.util.Locale

/**
 * set_alarm's approval card names the day (feature/alarm-no-ampm): "set an alarm for 7:00 AM tomorrow" /
 * "régler une alarme pour demain à 07:00", so a wrong am/pm guess for "alarm for 7" is easy to catch. The model's
 * summary stays "set an alarm for 7:00 AM" (ModelFacingTextGoldenTest).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlarmCardCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale): Resources =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val fr = listOf(res(Locale.CANADA_FRENCH), res(Locale.FRANCE))

    private fun clockAt(
        h: Int,
        m: Int,
    ): Clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, h, m).atZone(TEST_ZONE).toInstant(), TEST_ZONE)

    private fun card(
        r: Resources,
        now: Clock,
        args: String,
    ): String = ToolCopy.render(r, requireNotNull(SetAlarmTool(FakeLauncher(), now).approvalDisplay(args)))!!

    @Test fun englishCardNamesTheDay() {
        assertEquals("set an alarm for 7:00 PM today", card(en, clockAt(18, 59), """{"hour":19,"minute":0}"""))
        assertEquals("set an alarm for 7:00 AM tomorrow", card(en, clockAt(19, 0), """{"hour":7,"minute":0}"""))
        assertEquals("set an alarm for 7:00 AM today", card(en, clockAt(6, 59), """{"hour":7,"minute":0}"""))
        assertEquals("set an alarm for 12:00 AM tomorrow", card(en, clockAt(23, 30), """{"hour":0,"minute":0}"""))
        assertEquals("set an alarm for 12:00 PM today", card(en, clockAt(0, 0), """{"hour":12,"minute":0}"""))
        assertEquals("set an alarm for 6:30 AM tomorrow (\"run\")", card(en, clockAt(21, 0), """{"hour":6,"minute":30,"label":"run"}"""))
        // The exact minute that is now has already started: the clock app rings tomorrow.
        assertEquals("set an alarm for 7:00 AM tomorrow", card(en, clockAt(7, 0), """{"hour":7,"minute":0}"""))
    }

    @Test fun frenchCardNamesTheDay() {
        for (r in fr) {
            assertEquals("régler une alarme pour aujourd'hui à 19:00", card(r, clockAt(18, 59), """{"hour":19,"minute":0}"""))
            assertEquals("régler une alarme pour demain à 07:00", card(r, clockAt(19, 0), """{"hour":7,"minute":0}"""))
            assertEquals("régler une alarme pour demain à 00:00", card(r, clockAt(23, 30), """{"hour":0,"minute":0}"""))
            assertEquals(
                "régler une alarme pour demain à 06:30 («\u202Fcourse\u202F»)",
                card(r, clockAt(21, 0), """{"hour":6,"minute":30,"label":"course"}"""),
            )
        }
    }

    @Test fun modelSummaryIsUnchangedAndTheRegistryCardCarriesTheDay() =
        runBlocking {
            val tool = SetAlarmTool(FakeLauncher(), clockAt(12, 0))
            assertEquals("set an alarm for 7:00 PM", tool.approvalSummary("""{"hour":19,"minute":0}"""))
            val reg = ToolRegistry(listOf(tool), clock = { 0L }, newId = { "req" })
            val req = reg.dispatch(ToolNames.SET_ALARM, """{"hour":19,"minute":0}""", CallOrigin.USER).approvalRequest!!
            assertEquals("set an alarm for 7:00 PM", req.summary)
            assertEquals("set an alarm for 7:00 PM today", ToolCopy.summary(en, req))
            assertEquals("régler une alarme pour aujourd'hui à 19:00", ToolCopy.summary(fr[0], req))
        }

    @Test fun badArgsHaveNoDisplaySoTheCardFallsBackToTheSummary() {
        val tool = SetAlarmTool(FakeLauncher(), clockAt(12, 0))
        assertNull(tool.approvalDisplay("""{"hour":25}"""))
        assertNull(tool.approvalDisplay("""{}"""))
        assertEquals("set an alarm", tool.approvalSummary("""{}"""))
    }

    @Test fun displayKeepsOnlyTheShortenedLabel() {
        val d = SetAlarmTool(FakeLauncher(), clockAt(12, 0)).approvalDisplay("""{"hour":7,"minute":0,"label":"${"x".repeat(80)}"}""")
        assertEquals(40, (d as ToolText.AlarmSummary).label!!.length)
    }
}
