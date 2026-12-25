package com.kokannadian.companion.app.safety

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatHeader
import com.kokannadian.companion.chat.compliance.AiNoticeSchedule
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.compliance.InMemoryAiNoticeStore
import com.kokannadian.companion.chat.safety.CrisisResources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Store's #59 follow-ups, app side: items 1 (wiring), 2 (card language), 3 (R1 label layout), 4 (banner gating). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real text measurement for the R1 layout tests
class SafetyFollowupsAppTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val main = File("src/main/kotlin/com/kokannadian/companion/app")

    // ---- (1) wiring ----

    @Test fun `1 the app's controller uses the on-device second check`() {
        val s = File(main, "chat/ChatSession.kt").readText()
        assertTrue(s.contains("crisisSecondCheck = LlmYesNoCrisisCheck.onDevice(engine = { localEngine })"))
    }

    // ---- (2) crisis card language ----

    @Test fun `2 crisis card words and labels in french, numbers unchanged`() {
        for (set in CrisisResources.ALL) {
            val en = CrisisCardText.of(localizedResources(app, "en"), set)
            val fr = CrisisCardText.of(localizedResources(app, "fr"), set)
            // English strings match the bundled English labels (one source of truth for the wording).
            assertEquals(set.contacts.map { it.label }, en.labels)
            assertEquals(set.headline, en.headline)
            assertEquals(set.emergencyNote, en.emergencyNote)
            assertEquals("Support is available", en.title)
            assertEquals("Du soutien est disponible", fr.title)
            assertNotEquals(en.headline, fr.headline)
            assertEquals(set.contacts.size, fr.labels.size)
            fr.labels.zip(en.labels).forEach { (f, e) -> assertNotEquals(e, f) }
            set.contacts.forEach { assertTrue(it.key, CrisisCardText.labelRes(it.key) != null) }
        }
        val fr = CrisisCardText.of(localizedResources(app, "fr"), CrisisResources.CANADA)
        assertEquals(listOf("Appeler le 9-8-8", "Texter le 9-8-8", "Visiter 988.ca"), fr.labels)
        assertEquals("Si tu es en danger immédiat, appelle le 911.", fr.emergencyNote)
        // No language on the message = the device's.
        assertEquals(app.resources, localizedResources(app, null))
    }

    @Test fun `2 values-fr has every crisis string and nothing else is half translated`() {
        // approval_* (the approval card's buttons, #385) are checked in `2b` below, so this list stays as it was.
        val names = Regex("<string name=\"(?!approval_)([a-z0-9_]+)\"")
        val en = names.findAll(File("src/main/res/values/strings_crisis.xml").readText()).map { it.groupValues[1] }.toSet()
        val fr = names.findAll(File("src/main/res/values-fr/strings_crisis.xml").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(en, fr)
        // Crisis-only, plus the held-Send hint that promises crisis lines (values-fr/strings.xml, Store on #205) and the
        // chat Stop button's TalkBack label (label only; its visible word stays English like Mic and Done).
        // Plus strings_first_run.xml: the French first-run pass (Ko, 2026-12-24).
        assertEquals(
            listOf("strings.xml", "strings_crisis.xml", "strings_first_run.xml"),
            File("src/main/res/values-fr").list()!!.sorted(),
        )
        val frStrings = names.findAll(File("src/main/res/values-fr/strings.xml").readText()).map { it.groupValues[1] }.toList()
        // Plus the startup error and last-crash screens (RC2), so a French phone that can't start explains it in French.
        val startupError =
            listOf("title", "body", "retry", "copy", "copied", "app_info").map { "startup_error_$it" } +
                listOf("title", "body", "continue").map { "last_crash_$it" }
        // Plus the launcher icon card (character theme), asked before the home-screen icon changes.
        val launcherIcon = listOf("title", "body", "change", "keep", "failed").map { "launcher_icon_$it" }
        // Plus the companion picker cards, their TalkBack states and the switch divider (Companion Lead for Ko).
        val picker =
            listOf("selected", "not_selected", "coming_soon", "coming_soon_state").map { "companion_$it" } +
                listOf("maya", "adult_woman", "young_man", "adult_man").map { "companion_vibe_$it" } +
                "companion_switched_note"
        assertEquals(
            listOf("chat_held_while_replying", "chat_stop_reading_label") + startupError + launcherIcon + picker,
            frStrings,
        )
        val card = File(main, "safety/SafetyCards.kt").readText()
        assertTrue(card.contains("SystemCard.CRISIS -> CrisisCard(message.text, message.language)"))
        assertFalse(card.contains("\"Support is available\""))
        assertTrue(ComplianceCopy.CRISIS_LINE_FR.isNotBlank())
    }

    /** #385: the approval / permission card's three buttons are the only other French in app's values-fr/strings.xml. */
    @Test fun `2b values-fr has the approval card's buttons and only those`() {
        val approval = Regex("<string name=\"(approval_[a-z0-9_]+)\"")
        val fr = approval.findAll(File("src/main/res/values-fr/strings.xml").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("approval_allow", "approval_open_settings", "approval_not_now"), fr)
        val en = approval.findAll(File("src/main/res/values/strings.xml").readText()).map { it.groupValues[1] }.toSet()
        assertTrue("$fr all exist in English: $en", en.containsAll(fr))
    }

    // ---- (3) R1 label under the name, never truncated ----

    private class Layouts {
        var label: TextLayoutResult? = null
        var name: TextLayoutResult? = null
    }

    private fun renderHeader(
        name: String,
        withTrial: Boolean,
    ): Layouts {
        val out = Layouts()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            MaterialTheme {
                ChatHeader(name, onLabelLayout = { out.label = it }, onNameLayout = { out.name = it }) {
                    if (withTrial) AssistChip(onClick = {}, label = { Text("Trial: 3d · 20 msgs") })
                    TextButton(onClick = {}) { Text("Settings") }
                }
            }
        }
        repeat(5) { shadowOf(Looper.getMainLooper()).idleFor(20, TimeUnit.MILLISECONDS) }
        return out
    }

    private fun assertLabelWhole(l: Layouts) {
        val label = l.label!!
        assertEquals(ComplianceCopy.AI_LABEL, label.layoutInput.text.text)
        assertFalse("label overflows", label.hasVisualOverflow)
        assertEquals("label cut", ComplianceCopy.AI_LABEL.length, label.getLineEnd(label.lineCount - 1))
        val density = app.resources.displayMetrics.density
        assertTrue("label squeezed to ${label.size.width}px", label.size.width / density >= 100)
        assertEquals(1, l.name!!.lineCount)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp", fontScale = 2.0f)
    fun `3 at 320dp and font scale 2 the AI label wraps whole and a long name ellipsizes`() {
        val l = renderHeader("Maximiliana-Josephine the Magnificent", withTrial = true)
        assertLabelWhole(l)
        assertTrue(l.name!!.isLineEllipsized(0))
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp", fontScale = 1.3f)
    fun `3 at 320dp and font scale 1_3 the label is whole`() = assertLabelWhole(renderHeader("Maya", withTrial = true))

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `3 on a common phone width the label is whole next to the actions`() {
        val l = renderHeader("Maya", withTrial = true)
        assertLabelWhole(l)
        assertFalse(l.name!!.isLineEllipsized(0))
    }

    // ---- (4) no banner behind the age gate / notice / onboarding ----

    @Test fun `4 the session banner waits for the first-run screens and shows once`() {
        val store = InMemoryAiNoticeStore()
        var now = 1_800_000_000_000L
        var done = false
        val gate = AiNoticeGate(AiNoticeSchedule(store, { now }, { ZoneId.of("UTC") })) { done }
        repeat(3) {
            // onNewIntent -> greet() while the age screen or AI notice is up
            assertFalse(gate.ready)
            assertEquals(AiNoticeSchedule.Due.NONE, gate.check())
            assertEquals(AiNoticeSchedule.Due.NONE, gate.checkReminderOnly())
            now += 60_000
        }
        assertNull(store.lastNoticeAt) // nothing queued or used up
        assertNull(store.lastActivityAt)
        done = true // screens done, ChatScreen greets
        assertEquals(AiNoticeSchedule.Due.SESSION_START, gate.check())
        now += 60_000
        assertEquals(AiNoticeSchedule.Due.NONE, gate.check()) // a later overlay tap: no second banner
    }

    @Test fun `4 greet does nothing until the first-run screens are done`() {
        val s = File(main, "chat/ChatSession.kt").readText()
        assertTrue(Regex("fun greet\\(\\) =\\s*scope.launch \\{\\s*if \\(!aiNotice.ready\\) return@launch").containsMatchIn(s))
        assertTrue(
            Regex(
                "AiNoticeGate\\(AiNoticeSchedule\\(safety\\)\\) \\{\\s*SafetyGate.next\\(safety, safety.noticeAcknowledged\\) == SafetyStep.READY && onboarding.done",
            ).containsMatchIn(s),
        )
    }
}
