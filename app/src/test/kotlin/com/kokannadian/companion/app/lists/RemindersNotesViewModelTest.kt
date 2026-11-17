package com.kokannadian.companion.app.lists

import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Day
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Message
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Msg
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.When
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The screen's list / cancel / delete flows against a real [ToolRegistry] (the chat's approval path) with fake tools:
 * nothing changes without Allow, Not now changes nothing, and the registry's own 2-minute expiry turns the card into
 * "expired" with no timer in the ViewModel.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RemindersNotesViewModelTest {
    private val zone = ZoneId.of("America/Edmonton")
    private val now = Instant.parse("2026-10-29T20:00:00Z") // 2:00 PM local
    private val wall = Clock.fixed(now, zone)

    private val reminders = linkedMapOf<String, Pair<String, Long>>()
    private val notes = linkedMapOf<String, Pair<String?, String>>()
    private val calls = mutableListOf<String>()

    /** id → (repeat rule object, repeat_label) for the repeating ones, in list_reminders' v2 shape. */
    private val repeats = mutableMapOf<String, Pair<JSONObject, String>>()
    private val editArgs = mutableListOf<JSONObject>()
    private val listNotesArgs = mutableListOf<String>()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private inner class ListReminders : CompanionTool {
        override val name = ToolNames.LIST_REMINDERS
        override val description = "list"
        override val parametersJsonSchema = "{}"
        override val requiresConfirmation = false

        override suspend fun invoke(argsJson: String): ToolResult {
            val arr = JSONArray()
            reminders.forEach { (id, v) ->
                arr.put(
                    JSONObject()
                        .put("id", id)
                        .put("text", v.first)
                        .put("at_epoch_ms", v.second)
                        .apply {
                            val rep = repeats[id]
                            if (rep == null) {
                                put("repeat", JSONObject.NULL).put("repeat_label", "")
                            } else {
                                put("repeat", rep.first).put("repeat_label", rep.second)
                            }
                        },
                )
            }
            return ToolResult.success("ok", JSONObject().put("reminders", arr).toString())
        }
    }

    private inner class ListNotes : CompanionTool {
        override val name = ToolNames.LIST_NOTES
        override val description = "list"
        override val parametersJsonSchema = "{}"
        override val requiresConfirmation = false

        /** Like the real list_notes: at most `limit` (1-50) notes from `offset`, plus the `total` and `offset`. */
        override suspend fun invoke(argsJson: String): ToolResult {
            val a = JSONObject(argsJson)
            val limit = a.optInt("limit", 10)
            val offset = a.optInt("offset", 0)
            listNotesArgs += "limit=$limit offset=$offset"
            val arr = JSONArray()
            notes.entries.drop(offset).take(limit).forEach { (id, v) ->
                arr.put(JSONObject().put("id", id).put("title", v.first ?: JSONObject.NULL).put("body", v.second))
            }
            return ToolResult.success(
                "ok",
                JSONObject()
                    .put("notes", arr)
                    .put("total", notes.size)
                    .put("offset", offset)
                    .toString(),
            )
        }
    }

    /** cancel_reminder / delete_note stand-ins: bound to the id, gone → answered without a card. */
    private inner class RemoveById(
        override val name: String,
        private val store: MutableMap<String, *>,
        private val what: String,
    ) : CompanionTool {
        override val description = "remove"
        override val parametersJsonSchema = "{}"

        private fun id(args: String) = JSONObject(args).getString("id")

        override fun bindForApproval(argsJson: String): ApprovalBinding =
            if (id(argsJson) in store) {
                ApprovalBinding.Bind(argsJson)
            } else {
                ApprovalBinding.Reject(ToolResult(false, "I couldn't find that $what.", """{"error":"not_found"}"""))
            }

        override fun approvalSummary(argsJson: String) = "delete your $what \"${id(argsJson)}\""

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += "$name ${id(argsJson)}"
            return if (store.remove(id(argsJson)) != null) {
                ToolResult.success("Done: $what ${id(argsJson)}.")
            } else {
                ToolResult(false, "It's already gone.", """{"error":"not_found"}""")
            }
        }
    }

    /** edit_reminder stand-in: records the bound args; summary "change your reminder <id>". */
    private inner class EditTool : CompanionTool {
        override val name = ToolNames.EDIT_REMINDER
        override val description = "edit"
        override val parametersJsonSchema = "{}"

        override fun approvalSummary(argsJson: String) = "change your reminder \"${JSONObject(argsJson).getString("id")}\""

        override suspend fun invoke(argsJson: String): ToolResult {
            editArgs += JSONObject(argsJson)
            return ToolResult.success("Changed.")
        }
    }

    private fun TestScope.setup(): Pair<RemindersNotesViewModel, ToolRegistry> {
        val reg =
            ToolRegistry(
                listOf(
                    ListReminders(),
                    ListNotes(),
                    RemoveById(ToolNames.CANCEL_REMINDER, reminders, "reminder"),
                    RemoveById(ToolNames.DELETE_NOTE, notes, "note"),
                    EditTool(),
                ),
                clock = { testScheduler.currentTime }, // the registry's monotonic clock = virtual time
                expiryScope = backgroundScope,
            )
        val vm = RemindersNotesViewModel(reg, exactAlarms = { false }, clock = wall, io = Dispatchers.Main)
        vm.refresh()
        return vm to reg
    }

    private fun seed() {
        reminders["r1"] = "call mom" to now.plusSeconds(4 * 3600).toEpochMilli() // 6:00 PM today
        reminders["r2"] = "dentist" to now.plusSeconds(18 * 3600).toEpochMilli() // 8:00 AM tomorrow (2:00 PM + 18 h)
        notes["n1"] = "groceries" to "milk, eggs"
        notes["n2"] = null to "call the plumber\nabout the sink"
    }

    @Test fun listsRemindersAndNotesWithLabelsAndBadgeState() =
        runTest {
            seed()
            val (vm, _) = setup()
            val ui = vm.ui.value
            assertFalse(ui.loading)
            assertEquals(listOf("call mom", "dentist"), ui.reminders.map { it.text })
            assertEquals(
                listOf(
                    When(Day.TODAY, LocalDateTime.of(2026, 10, 29, 18, 0)),
                    When(Day.TOMORROW, LocalDateTime.of(2026, 10, 30, 8, 0)),
                ),
                ui.reminders.map {
                    it.whenAt
                },
            )
            assertFalse("no exact-alarm access -> inexact badge", ui.exactAlarms)
            assertEquals(listOf(NoteRow("n1", "groceries", "milk, eggs"), NoteRow("n2", "call the plumber", "about the sink")), ui.notes)
        }

    @Test fun emptyStates() =
        runTest {
            val (vm, _) = setup()
            assertFalse(vm.ui.value.loading)
            assertTrue(
                vm.ui.value.reminders
                    .isEmpty(),
            )
            assertTrue(
                vm.ui.value.notes
                    .isEmpty(),
            )
        }

    private fun seedNotes(n: Int) = (1..n).forEach { notes["n%03d".format(it)] = "note $it" to "body $it" }

    @Test fun everyNoteIsListedPastTheFirstPageOf50() =
        runTest {
            seedNotes(120)
            val (vm, _) = setup()
            val ui = vm.ui.value
            assertEquals((1..120).map { "n%03d".format(it) }, ui.notes.map { it.id })
            assertEquals("nothing left over", 0, ui.moreNotes)
            assertEquals(listOf("limit=50 offset=0", "limit=50 offset=50", "limit=50 offset=100"), listNotesArgs)
        }

    @Test fun exactlyOnePageReadsOnce() =
        runTest {
            seedNotes(50)
            val (vm, _) = setup()
            assertEquals(50, vm.ui.value.notes.size)
            assertEquals(0, vm.ui.value.moreNotes)
            assertEquals(listOf("limit=50 offset=0"), listNotesArgs)
        }

    @Test fun aNoteOnTheThirdPageCanBeDeletedAfterAllow() =
        runTest {
            seedNotes(120)
            val (vm, _) = setup()
            vm.deleteNote("n110")
            assertCard(vm, ListApprovalCard.Status.PENDING)
            assertTrue("nothing deleted before Allow", calls.isEmpty())
            vm.allow()
            assertEquals(listOf("delete_note n110"), calls)
            assertEquals(119, vm.ui.value.notes.size)
            assertFalse(
                vm.ui.value.notes
                    .any { it.id == "n110" },
            )
        }

    @Test fun pagesStopAt2000NotesAndTheRestIsCounted() =
        runTest {
            seedNotes(2_010)
            val (vm, _) = setup()
            assertEquals(RemindersNotesViewModel.NOTES_SHOWN_CAP, vm.ui.value.notes.size)
            assertEquals(2_000, RemindersNotesViewModel.NOTES_SHOWN_CAP) // hard cap unchanged
            assertEquals(10, vm.ui.value.moreNotes)
            assertEquals(RemindersNotesViewModel.MAX_NOTE_PAGES, listNotesArgs.size)
            // The overflow line itself (EN / FR) is RemindersScreenCopyTest's; here only the count it is given.
        }

    @Test fun deleteNoteShowsTheRegistryCardAndOnlyDeletesAfterAllow() =
        runTest {
            seed()
            val (vm, reg) = setup()
            vm.deleteNote("n1")
            val card = assertCard(vm, ListApprovalCard.Status.PENDING)
            assertEquals("delete your note \"n1\"", card.request.summary)
            assertEquals("the card is the registry's pending request", listOf(card.request.id), reg.pendingRequests.value.map { it.id })
            assertTrue("nothing deleted before Allow", calls.isEmpty())
            assertEquals(2, vm.ui.value.notes.size)

            vm.allow()
            assertEquals(listOf("delete_note n1"), calls)
            assertNull(vm.ui.value.card)
            assertEquals(Message.Tool("Done: note n1."), vm.ui.value.message)
            assertEquals(
                "list refreshed",
                listOf("n2"),
                vm.ui.value.notes
                    .map { it.id },
            )
            assertTrue(reg.pendingRequests.value.isEmpty())
        }

    @Test fun cancelReminderAfterAllowCancelsExactlyThatOne() =
        runTest {
            seed()
            val (vm, _) = setup()
            vm.cancelReminder("r2")
            assertCard(vm, ListApprovalCard.Status.PENDING)
            vm.allow()
            assertEquals(listOf("cancel_reminder r2"), calls)
            assertEquals(
                listOf("r1"),
                vm.ui.value.reminders
                    .map { it.id },
            )
        }

    @Test fun notNowDeniesInTheRegistryAndChangesNothing() =
        runTest {
            seed()
            val (vm, reg) = setup()
            vm.cancelReminder("r1")
            val req = assertCard(vm, ListApprovalCard.Status.PENDING).request
            vm.notNow()
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.NOTHING_CHANGED), vm.ui.value.message)
            assertTrue(calls.isEmpty())
            assertEquals(2, vm.ui.value.reminders.size)
            assertNull("denied: can't be approved any more", reg.approve(req.id))
            assertTrue(reg.pendingRequests.value.isEmpty())
        }

    @Test fun registryExpiryTurnsTheCardExpiredWithoutAnyTapAndAllowThenDoesNothing() =
        runTest {
            seed()
            val (vm, reg) = setup()
            vm.deleteNote("n1")
            assertCard(vm, ListApprovalCard.Status.PENDING)
            advanceTimeBy(ApprovalRequest.TTL_MILLIS - 1)
            runCurrent()
            assertCard(vm, ListApprovalCard.Status.PENDING)
            advanceTimeBy(2)
            runCurrent()
            assertCard(vm, ListApprovalCard.Status.EXPIRED)
            assertTrue(reg.pendingRequests.value.isEmpty())
            vm.allow() // the button isn't shown any more; even if it were, nothing runs
            assertTrue(calls.isEmpty())
            assertEquals(2, notes.size)
            vm.dismissCard()
            assertNull(vm.ui.value.card)
        }

    @Test fun goneBeforeTheCardIsAnsweredWithoutOne() =
        runTest {
            seed()
            val (vm, reg) = setup()
            notes.remove("n1") // deleted from chat meanwhile
            vm.deleteNote("n1")
            assertNull(vm.ui.value.card)
            assertEquals(Message.Tool("I couldn't find that note."), vm.ui.value.message)
            assertTrue(reg.pendingRequests.value.isEmpty())
            assertEquals(
                listOf("n2"),
                vm.ui.value.notes
                    .map { it.id },
            )
        }

    @Test fun goneAfterTheCardFailsCleanly() =
        runTest {
            seed()
            val (vm, _) = setup()
            vm.deleteNote("n1")
            notes.remove("n1")
            vm.allow()
            assertNull(vm.ui.value.card)
            assertEquals(Message.Tool("It's already gone."), vm.ui.value.message)
            assertEquals(listOf("n2"), notes.keys.toList())
        }

    @Test fun oneCardAtATime() =
        runTest {
            seed()
            val (vm, reg) = setup()
            vm.deleteNote("n1")
            vm.deleteNote("n2")
            vm.cancelReminder("r1")
            assertEquals(1, reg.pendingRequests.value.size)
            assertEquals(
                "delete your note \"n1\"",
                vm.ui.value.card!!
                    .request.summary,
            )
        }

    @Test fun repeatLabels() =
        runTest {
            val (vm, _) = setup()
            val in2Days = now.plusSeconds(2 * 86_400).toEpochMilli()
            assertEquals(When(Day.OTHER, LocalDateTime.of(2026, 10, 31, 14, 0)), vm.whenOf(in2Days))
            assertEquals(When(Day.TODAY, LocalDateTime.of(2026, 10, 29, 14, 0)), vm.whenOf(now.toEpochMilli()))
        }

    @Test fun repeatingRowShowsRuleFromRepeatLabel() =
        runTest {
            seed()
            repeats["r2"] = JSONObject().put("freq", "weekly").put(
                "days",
                org.json
                    .JSONArray()
                    .put("MON")
                    .put("FRI"),
            ) to
                "every week on Mon, Fri"
            val (vm, _) = setup()
            val (r1, r2) = vm.ui.value.reminders
            assertFalse(r1.repeating)
            assertEquals("", r1.repeatLabel)
            assertTrue(r2.repeating)
            assertEquals("weekly", r2.freq)
            assertEquals(setOf("MON", "FRI"), r2.days)
            assertEquals("every week on Mon, Fri", r2.repeatLabel)
            assertEquals(When(Day.TOMORROW, LocalDateTime.of(2026, 10, 30, 8, 0)), r2.whenAt)
        }

    @Test fun intervalRowShowsItsLabelAndEditsKeepItUnlessTheFrequencyChanges() =
        runTest {
            seed()
            repeats["r2"] =
                JSONObject()
                    .put("freq", "weekly")
                    .put("interval", 2)
                    .put("days", JSONArray().put("MON")) to "every 2 weeks on Mon"
            val (vm, _) = setup()
            val r2 = vm.ui.value.reminders[1]
            assertEquals(2, r2.interval)
            assertEquals("every 2 weeks on Mon", r2.repeatLabel)
            assertEquals(When(Day.TOMORROW, LocalDateTime.of(2026, 10, 30, 8, 0)), r2.whenAt)
            assertEquals(
                1,
                vm.ui.value.reminders[0]
                    .interval,
            )
            // Same frequency, new end date, no interval given (callers without the control): the interval is kept.
            vm.editReminder(r2, ReminderEditValues(r2.text, vm.editTimeText(r2), "weekly", setOf("MON"), until = "2027-03-01"))
            vm.allow()
            val kept = editArgs.removeAt(0).getJSONObject("repeat")
            assertEquals(2, kept.getInt("interval"))
            assertEquals("2027-03-01", kept.getString("until"))
            // A different frequency with no interval given starts over at 1 (the card shows old -> new before Allow).
            vm.editReminder(r2, ReminderEditValues(r2.text, vm.editTimeText(r2), "daily"))
            vm.allow()
            assertFalse(editArgs.single().getJSONObject("repeat").has("interval"))
        }

    @Test fun editSendsTheDialogsIntervalAndValidatesIt() =
        runTest {
            seed()
            repeats["r2"] =
                JSONObject()
                    .put("freq", "weekly")
                    .put("interval", 2)
                    .put("days", JSONArray().put("MON")) to "every 2 weeks on Mon"
            val (vm, _) = setup()
            val r2 = vm.ui.value.reminders[1]

            fun edit(
                freq: String,
                interval: String,
                days: Set<String> = if (freq == "weekly") setOf("MON") else emptySet(),
            ) = vm.editReminder(r2, ReminderEditValues(r2.text, vm.editTimeText(r2), freq, days, interval = interval))
            // The same interval and nothing else: nothing to change.
            edit("weekly", "2")
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.NOTHING_TO_CHANGE), vm.ui.value.message)
            // Out of range or not a number: a message, no card.
            for (bad in listOf("0", "53", "abc")) {
                edit("weekly", bad)
                assertNull(bad, vm.ui.value.card)
                assertEquals(bad, Message.Copy(Msg.BAD_INTERVAL_WEEKS, listOf(52)), vm.ui.value.message)
            }
            edit("monthly", "13")
            assertEquals(Message.Copy(Msg.BAD_INTERVAL_MONTHS, listOf(12)), vm.ui.value.message)
            edit("daily", "366")
            assertEquals(Message.Copy(Msg.BAD_INTERVAL_DAYS, listOf(365)), vm.ui.value.message)
            assertTrue(editArgs.isEmpty())
            // A new interval goes to the card, then to the tool on Allow.
            edit("weekly", "3")
            assertCard(vm, ListApprovalCard.Status.PENDING)
            vm.allow()
            assertEquals(3, editArgs.removeAt(0).getJSONObject("repeat").getInt("interval"))
            // Interval 1 is the plain rule (no field), and weekdays never send one.
            edit("weekly", "1")
            vm.allow()
            assertFalse(editArgs.removeAt(0).getJSONObject("repeat").has("interval"))
            edit("weekdays", "5")
            vm.allow()
            val wd = editArgs.single().getJSONObject("repeat")
            assertEquals("weekdays", wd.getString("freq"))
            assertFalse(wd.has("interval"))
        }

    // Legacy bare repeat names ("daily" → "every day") are now the screen's copy: RemindersScreenCopyTest.englishWhenAndRepeat.

    @Test fun editSendsOnlyChangesThroughTheApprovalCard() =
        runTest {
            seed()
            repeats["r2"] = JSONObject().put("freq", "daily") to "every day"
            val (vm, _) = setup()
            val r2 = vm.ui.value.reminders[1]
            assertEquals("2026-10-30 08:00", vm.editTimeText(r2))
            vm.editReminder(r2, ReminderEditValues("dentist", "2026-10-30 09:30", "none"))
            assertCard(vm, ListApprovalCard.Status.PENDING)
            assertTrue("nothing changes before Allow", editArgs.isEmpty())
            vm.allow()
            val a = editArgs.single()
            assertEquals("r2", a.getString("id"))
            assertFalse("text unchanged is not sent", a.has("text"))
            assertEquals("2026-10-30T09:30", a.getString("at"))
            assertTrue("Doesn't repeat sends repeat=null", a.has("repeat") && a.isNull("repeat"))
        }

    @Test fun editNotNowChangesNothingAndNoChangeOrBadTimeAsksNothing() =
        runTest {
            seed()
            val (vm, _) = setup()
            val r1 = vm.ui.value.reminders[0]
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "none"))
            assertEquals(null, vm.ui.value.card)
            assertEquals(Message.Copy(Msg.NOTHING_TO_CHANGE), vm.ui.value.message)
            vm.editReminder(r1, ReminderEditValues("call mom", "tomorrow-ish", "none"))
            assertEquals(null, vm.ui.value.card)
            assertEquals(Message.Copy(Msg.BAD_TIME), vm.ui.value.message)
            vm.editReminder(r1, ReminderEditValues("call mom and dad", vm.editTimeText(r1), "weekly"))
            assertCard(vm, ListApprovalCard.Status.PENDING)
            vm.notNow()
            assertTrue(editArgs.isEmpty())
        }

    @Test fun editWeeklyDaysUntilAndCountAreSentThroughTheCard() =
        runTest {
            seed()
            repeats["r2"] =
                JSONObject()
                    .put("freq", "weekly")
                    .put("days", JSONArray().put("MON").put("FRI"))
                    .put("until", "2026-12-31")
                    .put("count", 8) to "every week on Mon, Fri until Dec 31, 2026, 8 times in all"
            val (vm, _) = setup()
            val r2 = vm.ui.value.reminders[1]
            assertEquals(setOf("MON", "FRI"), r2.days)
            assertEquals("2026-12-31", r2.until)
            assertEquals(8, r2.count)
            vm.editReminder(
                r2,
                ReminderEditValues(
                    text = "dentist",
                    atLocal = vm.editTimeText(r2),
                    freq = "weekly",
                    days = setOf("TUE", "THU"),
                    until = "2027-01-15",
                    count = "5",
                ),
            )
            assertCard(vm, ListApprovalCard.Status.PENDING)
            vm.allow()
            val a = editArgs.single()
            assertFalse(a.has("text"))
            assertFalse(a.has("at"))
            val rep = a.getJSONObject("repeat")
            assertEquals("weekly", rep.getString("freq"))
            assertEquals(listOf("TUE", "THU"), (0 until rep.getJSONArray("days").length()).map { rep.getJSONArray("days").getString(it) })
            assertEquals("2027-01-15", rep.getString("until"))
            assertEquals(5, rep.getInt("count"))
        }

    @Test fun editRepeatValidationMatchesTheTool() =
        runTest {
            seed()
            val (vm, _) = setup()
            val r1 = vm.ui.value.reminders[0]
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "daily", until = "not-a-date"))
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.BAD_UNTIL), vm.ui.value.message)
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "daily", until = "2026-10-01"))
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.UNTIL_BEFORE_FIRST), vm.ui.value.message)
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "daily", count = "0"))
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.BAD_COUNT, listOf(1000)), vm.ui.value.message)
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "daily", until = "2037-01-01"))
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.UNTIL_TOO_FAR, listOf(10)), vm.ui.value.message)
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "yearly"))
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.BAD_FREQ), vm.ui.value.message)
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "weekly", days = setOf("XYZ")))
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.BAD_DAY), vm.ui.value.message)
            // days are ignored for non-weekly; changing only to daily still asks with freq=daily.
            vm.editReminder(r1, ReminderEditValues("call mom", vm.editTimeText(r1), "daily", days = setOf("MON")))
            assertCard(vm, ListApprovalCard.Status.PENDING)
            vm.allow()
            val daily = editArgs.single().getJSONObject("repeat")
            assertEquals("daily", daily.getString("freq"))
            assertFalse("days not sent for daily", daily.has("days"))
            // Same daily again with only stray days → nothing to change.
            editArgs.clear()
            repeats["r1"] = JSONObject().put("freq", "daily") to "every day"
            vm.refresh()
            val r1b =
                vm.ui.value.reminders
                    .first { it.id == "r1" }
            vm.editReminder(r1b, ReminderEditValues("call mom", vm.editTimeText(r1b), "daily", days = setOf("MON")))
            assertNull(vm.ui.value.card)
            assertEquals(Message.Copy(Msg.NOTHING_TO_CHANGE), vm.ui.value.message)
            assertTrue(editArgs.isEmpty())
        }

    @Test fun frequencyOnlyPathStillWorksWhenExtrasUnchanged() =
        runTest {
            seed()
            repeats["r2"] = JSONObject().put("freq", "daily") to "every day"
            val (vm, _) = setup()
            val r2 = vm.ui.value.reminders[1]
            vm.editReminder(r2, ReminderEditValues("dentist", vm.editTimeText(r2), "weekdays"))
            assertCard(vm, ListApprovalCard.Status.PENDING)
            vm.allow()
            val rep = editArgs.single().getJSONObject("repeat")
            assertEquals("weekdays", rep.getString("freq"))
            assertFalse(rep.has("days"))
            assertFalse(rep.has("until"))
            assertFalse(rep.has("count"))
        }

    @Test fun deleteAndSkipNextSendScopes() =
        runTest {
            seed()
            repeats["r2"] = JSONObject().put("freq", "daily") to "every day"
            val (vm, _) = setup()
            vm.skipNextReminder("r2")
            assertCard(vm, ListApprovalCard.Status.PENDING)
            vm.notNow()
            vm.dismissCard()
            vm.cancelReminder("r2")
            vm.allow()
            assertEquals(listOf("cancel_reminder r2"), calls)
        }

    private fun assertCard(
        vm: RemindersNotesViewModel,
        status: ListApprovalCard.Status,
    ): ListApprovalCard {
        val card = vm.ui.value.card
        assertNotNull("expected a $status card", card)
        assertEquals(status, card!!.status)
        return card
    }
}
