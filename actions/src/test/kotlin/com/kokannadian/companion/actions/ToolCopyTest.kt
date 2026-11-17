package com.kokannadian.companion.actions

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.reminders.ToolCopy
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.DisplayText
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * The tools' user-facing display text ([ToolText] / [ToolCopy]): in English it renders exactly the tools' English
 * message / summary / repeat_label for the same call (parity, so the screen reads as before), and in fr-CA and fr-FR
 * every line is French (no English fallback) with French spacing. The model-facing English itself is pinned by
 * [ModelFacingTextGoldenTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ToolCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale): Resources =
        context
            .createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
            .resources

    private val en = res(Locale.US)
    private val frCa = res(Locale.CANADA_FRENCH)
    private val frFr = res(Locale.FRANCE)
    private val fr = listOf(frCa, frFr)

    private var saved: Locale = Locale.getDefault()

    @Before fun pinLocale() {
        saved = Locale.getDefault()
        Locale.setDefault(Locale.US) // the tools' English is always en-US; the host's locale must not matter
    }

    @After fun restoreLocale() = Locale.setDefault(saved)

    private fun render(
        r: Resources,
        d: DisplayText?,
    ): String = ToolCopy.render(r, requireNotNull(d) { "no display text" })!!

    // ---- English parity over a scripted run of every covered call ----

    private class Seen(
        val what: String,
        val english: String,
        val display: DisplayText?,
    )

    /** Every result / summary / repeat rule the covered tools produce for a fixed store, with its English. */
    private fun script(): List<Seen> =
        runBlocking {
            val g = TestGraph()
            val out = mutableListOf<Seen>()
            val now = TEST_NOW

            fun at(minutes: Long) = now.plusSeconds(minutes * 60).toEpochMilli()
            g.engine.add(Reminder("r1", "call mom", at(240), Repeat.NONE, now.toEpochMilli()))
            g.engine.add(
                Reminder(
                    "r2",
                    "water plants",
                    at(18 * 60),
                    Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), interval = 2),
                    now.toEpochMilli(),
                    zoneId = TEST_ZONE.id,
                    anchor = LocalDateTime.of(2026, 10, 30, 8, 0),
                ),
            )
            g.engine.add(
                Reminder(
                    "r3",
                    "pay rent",
                    at(3 * 24 * 60),
                    Repeat(Freq.MONTHLY, until = LocalDate.of(2027, 6, 1), count = 2),
                    now.toEpochMilli(),
                    zoneId = TEST_ZONE.id,
                    anchor = LocalDateTime.of(2026, 11, 1, 9, 0),
                ),
            )
            g.engine.add(
                Reminder("r4", "call mom's doctor", at(300), Repeat(Freq.DAILY), now.toEpochMilli(), zoneId = TEST_ZONE.id)
                    .copy(snoozeAtMillis = at(30)),
            )
            g.engine.add(
                Reminder("r5", "renew passport", at(400 * 24 * 60), Repeat.NONE, now.toEpochMilli()),
            )
            g.notes.add(Note("n1", "groceries", "milk, eggs", now.toEpochMilli()))
            g.notes.add(Note("n2", null, "call the plumber\nabout the sink", now.toEpochMilli()))
            g.notes.add(Note("n3", "groceries for the party", "chips", now.toEpochMilli()))
            g.notes.add(Note("n4", "x".repeat(80), "long", now.toEpochMilli()))
            val tools = g.graph.tools.associateBy { it.name }

            val list = tools.getValue(ToolNames.LIST_REMINDERS).invoke("{}", CallOrigin.USER)
            val rows = JSONObject(list.data!!).getJSONArray("reminders")
            for (i in 0 until rows.length()) {
                val o = rows.getJSONObject(i)
                val label = o.getString("repeat_label")
                val d = list.itemDisplay[o.getString("id")]
                if (label.isEmpty()) assertNull(d) else out += Seen("rule ${o.getString("id")}", label, d)
            }

            suspend fun call(
                n: String,
                args: String,
            ) {
                val t = tools.getValue(n)
                out += Seen("summary $n $args", t.approvalSummary(args), t.approvalDisplay(args))
                val b = t.bindForApproval(args)
                if (b is ApprovalBinding.Reject) out += Seen("reject $n $args", b.result.message, b.result.display)
                val r = t.invoke(args, CallOrigin.USER)
                out += Seen("invoke $n $args", r.message, r.display)
            }
            call(ToolNames.CANCEL_REMINDER, """{"id":"nope"}""")
            call(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""")
            call(ToolNames.CANCEL_REMINDER, """{"text":"zzz"}""")
            call(ToolNames.CANCEL_REMINDER, """{"text":"${"y".repeat(90)}"}""")
            call(ToolNames.CANCEL_REMINDER, """{}""")
            call(ToolNames.CANCEL_REMINDER, """{"at":"soon"}""")
            call(ToolNames.CANCEL_REMINDER, """{"id":"r2","scope":"sometimes"}""")
            call(ToolNames.CANCEL_REMINDER, """{"id":"r4"}""") // snoozed, repeating
            call(ToolNames.EDIT_REMINDER, """{"id":"nope","text":"x"}""")
            call(ToolNames.EDIT_REMINDER, """{}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1"}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1","at":"2026-10-30T08:00","in_minutes":5}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1","in_minutes":0}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1","text":"call mom"}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1","at":"2020-01-01T08:00"}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1","at":"2030-01-01T08:00"}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1","at":"soon"}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r5","text":"renew passport now"}""") // next year's date
            call(ToolNames.EDIT_REMINDER, """{"id":"r2","repeat":{"freq":"weekly","interval":3,"days":["MON"]}}""")
            call(ToolNames.EDIT_REMINDER, """{"id":"r1","text":"call mom back","at":"2026-10-30T09:15","repeat":"daily"}""")
            call(ToolNames.CANCEL_REMINDER, """{"id":"r2","scope":"next"}""")
            call(ToolNames.CANCEL_REMINDER, """{"id":"r3","scope":"next"}""")
            call(ToolNames.CANCEL_REMINDER, """{"id":"r3","scope":"next"}""") // the last one
            call(ToolNames.CANCEL_REMINDER, """{"id":"r5"}""")
            call(ToolNames.DELETE_NOTE, """{"id":"nope"}""")
            call(ToolNames.DELETE_NOTE, """{"text":"groc"}""")
            call(ToolNames.DELETE_NOTE, """{"text":"groceries"}""")
            call(ToolNames.DELETE_NOTE, """{"text":"plumber"}""")
            call(ToolNames.DELETE_NOTE, """{"id":"n4"}""")
            call(ToolNames.DELETE_NOTE, """{}""")

            // The registry's card: its request carries the display next to the unchanged summary.
            val reg = ToolRegistry(g.graph.tools, clock = { 0L }, newId = { "req" })
            val gated = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"id":"r1"}""", CallOrigin.USER)
            val req = gated.approvalRequest!!
            out += Seen("card", req.summary, req.display)
            assertEquals("Waiting for your OK to ${req.summary}.", gated.message)
            out
        }

    @Test fun englishRendersExactlyTheToolsEnglish() {
        val seen = script()
        assertTrue(seen.size > 60)
        for (s in seen) {
            assertNotNull("${s.what}: no display text", s.display)
            assertEquals(s.what, s.english, render(en, s.display))
        }
    }

    @Test fun englishRuleAndWhenParityAcrossShapes() {
        val anchors = listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 28, 29, 30, 31).map { LocalDateTime.of(2026, 1, it, 9, 0) } + null
        val dayss = listOf(emptySet(), setOf(DayOfWeek.SUNDAY), setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY))
        var n = 0
        for (f in Freq.entries) {
            for (interval in listOf(1, 2, 12)) {
                for (anchor in anchors) {
                    for (until in listOf(null, LocalDate.of(2027, 9, 5))) {
                        for (count in listOf(null, 1, 2, 1000)) {
                            for (days in if (f == Freq.WEEKLY) dayss else listOf(emptySet())) {
                                val rep = Repeat(f, days, until, count, if (f == Freq.WEEKDAYS) 1 else interval)
                                assertEquals(rep.toString(), ReminderTime.repeatLabel(rep, anchor), render(en, ToolText.Rule(rep, anchor)))
                                n++
                            }
                        }
                    }
                }
            }
        }
        assertTrue(n > 500)
        assertEquals("", render(en, ToolText.Rule(Repeat.NONE, null)))
        for (minutes in listOf(0L, 600L, 601L, 1800L, 3 * 1440L, 200 * 1440L, 400 * 1440L)) {
            val at = TEST_NOW.plusSeconds(minutes * 60)
            val r = ToolText.Reminder("x", at.toEpochMilli(), null, null, TEST_NOW.toEpochMilli(), TEST_ZONE.id)
            assertEquals("\"x\" at " + ReminderTime.describe(at, TEST_NOW, TEST_ZONE), render(en, r))
        }
    }

    // ---- French: every line French, French spacing, no English fallback ----

    private val reminderToday =
        ToolText.Reminder("appeler maman", TEST_NOW.plusSeconds(4 * 3600).toEpochMilli(), null, null, TEST_NOW.toEpochMilli(), TEST_ZONE.id)
    private val weekly =
        ToolText.Rule(Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), interval = 2), null)
    private val repeating =
        ToolText.Reminder(
            "arroser les plantes",
            TEST_NOW.plusSeconds(18 * 3600).toEpochMilli(),
            weekly,
            TEST_NOW.plusSeconds(1800).toEpochMilli(),
            TEST_NOW.toEpochMilli(),
            TEST_ZONE.id,
        )

    /** One of every [ToolText] shape (French user text, so any English left is ours). */
    private val everyShape: List<ToolText> =
        Fixed.entries.map { ToolText.Line(it) } +
            listOf(
                reminderToday,
                repeating,
                weekly,
                ToolText.Rule(Repeat(Freq.MONTHLY, until = LocalDate.of(2027, 6, 1), count = 5), LocalDateTime.of(2026, 1, 31, 9, 0)),
                ToolText.Rule(Repeat(Freq.DAILY, count = 1), null),
                ToolText.Rule(Repeat(Freq.WEEKDAYS), null),
                ToolText.Cancelled(reminderToday),
                ToolText.SkippedLast(repeating),
                ToolText.SkippedNext(repeating),
                ToolText.Changed(reminderToday),
                ToolText.AlreadyIs(reminderToday),
                ToolText.RemindersMatch(listOf(reminderToday, repeating)),
                ToolText.NoteDeleted("courses"),
                ToolText.NotesMatch(listOf("courses", "courses pour la fête")),
                ToolText.SkipNextSummary(repeating),
                ToolText.CancelRepeatingSummary(repeating),
                ToolText.CancelSummary(reminderToday),
                ToolText.CancelTextSummary("maman"),
                ToolText.ChangeSummary(reminderToday, repeating),
                ToolText.DeleteNoteSummary("courses"),
                ToolText.AppFailure(ToolText.AppFailure.Kind.NOT_INSTALLED, "Spotify"),
                ToolText.AppFailure(ToolText.AppFailure.Kind.CANT_OPEN, "Spotify"),
                ToolText.AppFailure(ToolText.AppFailure.Kind.DIDNT_OPEN, "Spotify"),
                ToolText.AppsMatch(listOf("Notes", "Notes Pro")),
                ToolText.ReminderSet("appeler maman", reminderToday.atMillis, null, TEST_NOW.toEpochMilli(), TEST_ZONE.id, null),
                ToolText.ReminderSet("arroser les plantes", repeating.atMillis, weekly, TEST_NOW.toEpochMilli(), TEST_ZONE.id, "Companion"),
            )

    private val englishWords =
        Regex(
            "\\b(reminder|reminders|today|tomorrow|every|until|once|times|next|cancel|cancelled|skip|skipped|" +
                "change|changed|delete|deleted|which|couldn't|your|the|snoozed|weekday|month|week|day|days|PM|AM)\\b",
            RegexOption.IGNORE_CASE,
        )

    @Test fun frenchHasNoEnglishFallback() {
        for (r in fr) {
            for (t in everyShape) {
                val f = render(r, t)
                val e = render(en, t)
                assertFalse("$t: English left in \"$f\"", englishWords.containsMatchIn(f))
                if (t !is ToolText.Rule || t.repeat.freq != null) assertNotEquals("$t: same as English", e, f)
                assertFalse("$t: ASCII space before ?!;: in \"$f\"", Regex(" [?!;:]").containsMatchIn(f))
                assertFalse("$t: ASCII quotes in \"$f\"", f.contains('"'))
                Regex("[?!;]").findAll(f).forEach { m ->
                    assertEquals("$t: U+202F before ${m.value} in \"$f\"", '\u202F', f[m.range.first - 1])
                }
                Regex(":").findAll(f).forEach { m ->
                    if (!f.substring(m.range.first - 2, m.range.first).all { it.isDigit() }) { // not "18:00"
                        assertEquals("$t: U+00A0 before : in \"$f\"", '\u00A0', f[m.range.first - 1])
                    }
                }
                Regex("«").findAll(f).forEach { m -> assertEquals("$t: «\u202F in \"$f\"", '\u202F', f[m.range.first + 1]) }
                Regex("»").findAll(f).forEach { m -> assertEquals("$t: \u202F» in \"$f\"", '\u202F', f[m.range.first - 1]) }
            }
        }
    }

    @Test fun frenchLines() {
        for (r in fr) {
            assertEquals("«\u202Fappeler maman\u202F» aujourd'hui à 18:00", render(r, reminderToday))
            assertEquals(
                "Rappel annulé\u00A0: «\u202Fappeler maman\u202F» aujourd'hui à 18:00.",
                render(r, ToolText.Cancelled(reminderToday)),
            )
            assertEquals("toutes les 2 semaines (lun., ven.)", render(r, weekly))
            assertEquals(
                "«\u202Farroser les plantes\u202F» toutes les 2 semaines (lun., ven.), prochain rappel demain à 08:00, reporté (aujourd'hui à 14:30)",
                render(r, repeating),
            )
            assertEquals(
                "chaque mois, le 31 (ou le dernier jour du mois) jusqu'au 1 juin 2027, 5 fois en tout",
                render(
                    r,
                    ToolText.Rule(Repeat(Freq.MONTHLY, until = LocalDate.of(2027, 6, 1), count = 5), LocalDateTime.of(2026, 1, 31, 9, 0)),
                ),
            )
            assertEquals("chaque mois, le 1er", render(r, ToolText.Rule(Repeat(Freq.MONTHLY), LocalDateTime.of(2026, 1, 1, 9, 0))))
            // Only the 1st takes "er"; other days are bare numbers, as French writes dates ("le 2", "le 21").
            for (d in listOf(2, 3, 11, 21, 22, 23)) {
                assertEquals("chaque mois, le $d", render(r, ToolText.Rule(Repeat(Freq.MONTHLY), LocalDateTime.of(2026, 1, d, 9, 0))))
            }
            // The change summary breaks before the arrow so old and new each start a line on a narrow card.
            assertEquals(
                "modifier ton rappel «\u202Fappeler maman\u202F» aujourd'hui à 18:00\n→ «\u202Fappeler maman\u202F» demain à 08:00",
                render(r, ToolText.ChangeSummary(reminderToday, reminderToday.copy(atMillis = reminderToday.atMillis + 14 * 3_600_000L))),
            )
            assertEquals("chaque jour, une seule fois", render(r, ToolText.Rule(Repeat(Freq.DAILY, count = 1), null)))
            assertEquals("tous les 3 jours", render(r, ToolText.Rule(Repeat(Freq.DAILY, interval = 3), null)))
            assertEquals("en semaine", render(r, ToolText.Rule(Repeat(Freq.WEEKDAYS), null)))
            assertEquals("Note supprimée\u00A0: «\u202Fcourses\u202F».", render(r, ToolText.NoteDeleted("courses")))
            assertEquals(
                "Plusieurs notes correspondent\u00A0: «\u202Fcourses\u202F»\u202F; «\u202Fcourses pour la fête\u202F». Laquelle\u202F?",
                render(r, ToolText.NotesMatch(listOf("courses", "courses pour la fête"))),
            )
            assertEquals("supprimer ta note «\u202Fcourses\u202F»", render(r, ToolText.DeleteNoteSummary("courses")))
            assertEquals("annuler ton rappel «\u202Fmaman\u202F»", render(r, ToolText.CancelTextSummary("maman")))
            assertEquals("Quel rappel dois-je annuler\u202F?", render(r, ToolText.Line(Fixed.WHICH_REMINDER_CANCEL)))
            assertEquals("Je n'ai pas pu lire tes notes.", render(r, ToolText.Line(Fixed.READ_NOTES_FAILED)))
        }
    }

    @Test fun frenchDateOnAnotherDay() {
        val other =
            ToolText.Reminder(
                "payer le loyer",
                TEST_NOW.plusSeconds(2 * 86_400).toEpochMilli(),
                null,
                null,
                TEST_NOW.toEpochMilli(),
                TEST_ZONE.id,
            )
        for (r in fr) {
            val s = render(r, other)
            assertTrue(s, s == "«\u202Fpayer le loyer\u202F» le sam. 31 oct. à 14:00")
        }
        assertEquals("\"payer le loyer\" at 2:00 PM on Sat, Oct 31", render(en, other))
    }

    // ---- fallback ----

    @Test fun unknownDisplayFallsBackToTheEnglish() {
        val foreign = object : DisplayText {}
        assertNull(ToolCopy.render(en, foreign))
        assertEquals("plain", ToolCopy.result(frFr, ToolResult(false, "plain", display = foreign)))
        assertEquals("plain", ToolCopy.result(frFr, ToolResult(false, "plain")))
    }
}
