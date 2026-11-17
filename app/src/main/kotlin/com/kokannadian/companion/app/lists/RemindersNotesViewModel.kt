package com.kokannadian.companion.app.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kokannadian.companion.core.tools.ApprovalErrors
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

data class ReminderRow(
    val id: String,
    val text: String,
    val atMillis: Long,
    /** "Today, 6:00 PM", "Tomorrow, 8:00 AM", "Fri, Oct 30, 9:15 AM"; plus ", every day" etc. for a repeating one. */
    val whenLabel: String,
    /** The last time it came due, the notification couldn't be shown (kept and retried). */
    val missed: Boolean = false,
    /** list_reminders' `repeat_label` ("every week on Mon, Fri"); "" for a one-time reminder. */
    val repeatLabel: String = "",
    /** `repeat.freq` ("daily", "weekdays", "weekly", "monthly") or "none": the edit dialog's starting choice. */
    val freq: String = "none",
    /** Weekly only: `repeat.days` wire names (`MON`…`SUN`); empty = tool default (weekday of the first occurrence). */
    val days: Set<String> = emptySet(),
    /** `repeat.until` as `YYYY-MM-DD`, or null if the series has no end date. */
    val until: String? = null,
    /** `repeat.count` (total including the first), or null if unlimited. */
    val count: Int? = null,
    /** `repeat.interval` (every Nth day / week / month); 1 when absent. The edit dialog's starting interval. */
    val interval: Int = 1,
    /** The model wrote it (`ai_written`): the row shows the "Written by …" label (EU-AI-OUTPUT-MARKING-SPEC E1). */
    val aiWritten: Boolean = false,
) {
    val repeating: Boolean get() = freq != "none"
}

/** What the edit dialog Save sends: text, time, frequency, and (when repeating) weekly days / until / count. */
data class ReminderEditValues(
    val text: String,
    val atLocal: String,
    val freq: String,
    /** Weekly only; ignored for other frequencies. Wire names `MON`…`SUN`. */
    val days: Set<String> = emptySet(),
    /** Optional end date `YYYY-MM-DD`; blank clears / omits until. */
    val until: String = "",
    /** Optional total times (1…1000); blank clears / omits count. */
    val count: String = "",
    /**
     * Every N days / weeks / months ([ReminderIntervalInput] limits); ignored for "none" and weekdays. Blank (callers
     * without the control) keeps the row's interval when the frequency stays the same, else 1.
     */
    val interval: String = "",
)

data class NoteRow(
    val id: String,
    val title: String,
    /** Body, one line, shortened; empty when the title already is the body's first line. */
    val preview: String,
    /** The model wrote it (`ai_written`): the row shows the "Written by …" label. */
    val aiWritten: Boolean = false,
)

/** The Allow / Not now card on this screen, mirroring the registry's state for [request]. */
data class ListApprovalCard(
    val request: ApprovalRequest,
    val status: Status = Status.PENDING,
) {
    enum class Status {
        /** In the registry's pendingRequests: Allow / Not now work. */
        PENDING,

        /** Allow tapped, the approved call is running. */
        RUNNING,

        /** The registry expired it (2 minutes, elapsedRealtime). Nothing ran; only Dismiss is offered. */
        EXPIRED,
    }
}

data class RemindersNotesUi(
    val loading: Boolean = true,
    val reminders: List<ReminderRow> = emptyList(),
    val notes: List<NoteRow> = emptyList(),
    /** Notes past the 2,000 most recent; [moreNotesMessage] explains the residual. */
    val moreNotes: Int = 0,
    /** Exact-alarm access right now: reminders are armed exactly (else inexact: up to about an hour late, or later while the phone is asleep). */
    val exactAlarms: Boolean = true,
    val card: ListApprovalCard? = null,
    /** Short result line ("Deleted your note "groceries"."), or a load error. */
    val message: String? = null,
)

/**
 * Reminders & Notes screen. Reads with list_reminders / list_notes and changes things with edit_reminder /
 * cancel_reminder (scope all, or next to skip one of a repeating reminder) / delete_note,
 * all through the app's one [ToolRegistry] (ChatSession.tools), so it uses the *same* approval path as the chat:
 * dispatch → the registry returns an [ApprovalRequest] → the card shows it → Allow = [ToolRegistry.approve] + dispatch
 * with that approval; Not now = [ToolRegistry.deny]. Nothing is cancelled or deleted without the tap.
 *
 * Expiry is the registry's: this screen runs no timer. It observes [ToolRegistry.expired] and
 * [ToolRegistry.pendingRequests]; when its request leaves the pending list unanswered, the card turns "expired".
 */
class RemindersNotesViewModel(
    private val tools: ToolRegistry,
    private val exactAlarms: () -> Boolean,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _ui = MutableStateFlow(RemindersNotesUi())
    val ui: StateFlow<RemindersNotesUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch { tools.expired.collect { expiredFromRegistry(it.id) } }
        viewModelScope.launch {
            tools.pendingRequests.collect { pending ->
                val card = _ui.value.card ?: return@collect
                if (card.status == ListApprovalCard.Status.PENDING && pending.none { it.id == card.request.id }) {
                    expiredFromRegistry(card.request.id) // left the list without Allow / Not now from here
                }
            }
        }
    }

    /** Reload both lists (on open, on resume, and after every change). */
    fun refresh() {
        viewModelScope.launch { reload() }
    }

    /** Delete: a repeating reminder stops for good (cancel_reminder scope "all"). */
    fun cancelReminder(id: String) = ask(ToolNames.CANCEL_REMINDER, JSONObject().put("id", id).put("scope", "all"))

    /** Skip next (repeating only): cancel_reminder scope "next". */
    fun skipNextReminder(id: String) = ask(ToolNames.CANCEL_REMINDER, JSONObject().put("id", id).put("scope", "next"))

    fun deleteNote(id: String) = ask(ToolNames.DELETE_NOTE, JSONObject().put("id", id))

    /**
     * The edit dialog's Save: edit_reminder with only what changed. The card then shows old → new and nothing changes
     * before Allow. "Doesn't repeat" sends `"repeat": null`. Changing frequency, weekly days, until or count sends a
     * full `repeat` object (same shape as set_reminder / the chat model); leaving them alone keeps the stored rule.
     */
    fun editReminder(
        row: ReminderRow,
        edit: ReminderEditValues,
    ) {
        val args = JSONObject().put("id", row.id)
        if (edit.text.trim() != row.text) args.put("text", edit.text.trim())
        val newAt =
            try {
                LocalDateTime.parse(edit.atLocal.trim(), EDIT_FORMAT)
            } catch (e: DateTimeParseException) {
                _ui.update { it.copy(message = "Use a date and time like 2026-10-30 08:00.") }
                return
            }
        if (newAt != localOf(row.atMillis)) args.put("at", newAt.toString())
        val repeatJson = buildRepeatChange(row, edit, newAt.toLocalDate()) ?: return
        if (repeatJson != UNCHANGED) args.put("repeat", repeatJson)
        if (args.length() == 1) {
            _ui.update { it.copy(message = "Nothing to change.") }
            return
        }
        ask(ToolNames.EDIT_REMINDER, args)
    }

    /**
     * null = validation failed (message already set); [UNCHANGED] = leave the stored rule alone;
     * [JSONObject.NULL] = stop repeating; otherwise a full repeat object for the tool.
     */
    private fun buildRepeatChange(
        row: ReminderRow,
        edit: ReminderEditValues,
        firstDate: LocalDate,
    ): Any? {
        val freq = edit.freq
        if (freq !in FREQS.map { it.first }) {
            _ui.update { it.copy(message = "I can repeat reminders daily, on weekdays, weekly or monthly.") }
            return null
        }
        if (freq == "none") {
            return if (row.freq == "none") UNCHANGED else JSONObject.NULL
        }
        val days =
            if (freq == "weekly") {
                val picked =
                    edit.days
                        .map { it.uppercase() }
                        .filter { it in WEEK_DAY_WIRES }
                        .toSet()
                if (edit.days.any { it.uppercase() !in WEEK_DAY_WIRES }) {
                    _ui.update { it.copy(message = "I didn't recognise that day. Use Mon-Sun.") }
                    return null
                }
                // Empty is allowed (tool defaults to the weekday of the first occurrence), matching set_reminder.
                picked
            } else {
                emptySet()
            }
        val untilStr = edit.until.trim()
        val until: LocalDate? =
            if (untilStr.isEmpty()) {
                null
            } else {
                try {
                    LocalDate.parse(untilStr.take(10))
                } catch (e: DateTimeParseException) {
                    _ui.update { it.copy(message = "I couldn't understand the end date. Use a date like 2026-12-31.") }
                    return null
                }
            }
        if (until != null) {
            if (until.isBefore(firstDate)) {
                _ui.update { it.copy(message = "The end date is before the first reminder.") }
                return null
            }
            if (until.isAfter(firstDate.plusYears(MAX_UNTIL_YEARS))) {
                _ui.update { it.copy(message = "The end date can be at most $MAX_UNTIL_YEARS years away.") }
                return null
            }
        }
        val countStr = edit.count.trim()
        val count: Int? =
            if (countStr.isEmpty()) {
                null
            } else {
                val n = countStr.toIntOrNull()
                if (n == null || n !in 1..MAX_REPEAT_COUNT) {
                    _ui.update { it.copy(message = "The number of times should be a whole number from 1 to $MAX_REPEAT_COUNT.") }
                    return null
                }
                n
            }
        val interval: Int =
            when {
                ReminderIntervalInput.maxFor(freq) == null -> 1
                edit.interval.isBlank() -> if (freq == row.freq) row.interval else 1
                else ->
                    ReminderIntervalInput.parse(edit.interval, freq) ?: run {
                        val max = ReminderIntervalInput.maxFor(freq)
                        val unit = INTERVAL_UNITS[freq]
                        _ui.update { it.copy(message = "How often should it repeat? Use a whole number from 1 to $max $unit.") }
                        return null
                    }
            }
        val same =
            freq == row.freq &&
                interval == row.interval &&
                days == (if (freq == "weekly") row.days else emptySet()) &&
                until?.toString() == row.until &&
                count == row.count
        if (same) return UNCHANGED
        return JSONObject().put("freq", freq).apply {
            if (interval > 1) put("interval", interval)
            if (freq == "weekly" && days.isNotEmpty()) {
                put("days", JSONArray(WEEK_DAY_WIRES.filter { it in days }))
            }
            until?.let { put("until", it.toString()) }
            count?.let { put("count", it) }
        }
    }

    /** The edit dialog's starting time text. */
    fun editTimeText(row: ReminderRow): String = localOf(row.atMillis).format(EDIT_FORMAT)

    private fun localOf(atMillis: Long): LocalDateTime =
        Instant
            .ofEpochMilli(atMillis)
            .atZone(clock.zone)
            .toLocalDateTime()
            .truncatedTo(ChronoUnit.MINUTES)

    /** Allow on the card: approve exactly the request it shows, then run it once. */
    fun allow() {
        val card = _ui.value.card ?: return
        if (card.status != ListApprovalCard.Status.PENDING) return
        _ui.update { it.copy(card = card.copy(status = ListApprovalCard.Status.RUNNING)) }
        viewModelScope.launch {
            val req = card.request
            val approval = tools.approve(req.id)
            if (approval == null) { // the registry no longer has it pending: expired (or answered elsewhere)
                expiredFromRegistry(req.id, force = true)
                return@launch
            }
            val r = withContext(io) { tools.dispatch(req.tool, req.argsJson, CallOrigin.USER, approval) }
            if (errorOf(r) == ApprovalErrors.EXPIRED) {
                expiredFromRegistry(req.id, force = true)
                return@launch
            }
            _ui.update { it.copy(card = null, message = r.message) }
            reload()
        }
    }

    /** Not now: the registry denies the request; nothing changes. */
    fun notNow() {
        val card = _ui.value.card ?: return
        tools.deny(card.request.id)
        _ui.update { it.copy(card = null, message = "Okay, nothing changed.") }
    }

    /** Dismiss an expired card. */
    fun dismissCard() {
        val card = _ui.value.card ?: return
        if (card.status == ListApprovalCard.Status.EXPIRED) _ui.update { it.copy(card = null) }
    }

    fun clearMessage() = _ui.update { it.copy(message = null) }

    /** Leaving the screen with a card up counts as Not now, so Maya isn't left holding up a card nobody can see. */
    override fun onCleared() {
        _ui.value.card
            ?.takeIf { it.status == ListApprovalCard.Status.PENDING }
            ?.let { tools.deny(it.request.id) }
        super.onCleared()
    }

    private fun ask(
        tool: String,
        args: JSONObject,
    ) {
        if (_ui.value.card
                ?.status
                .let { it == ListApprovalCard.Status.PENDING || it == ListApprovalCard.Status.RUNNING }
        ) {
            return
        }
        viewModelScope.launch {
            val r = withContext(io) { tools.dispatch(tool, args.toString(), CallOrigin.USER) }
            val req = r.approvalRequest
            if (req != null) {
                _ui.update { it.copy(card = ListApprovalCard(req), message = null) }
            } else {
                // Answered without a card (already gone, bad id) or, never for these tools, auto-approved.
                _ui.update { it.copy(message = r.message) }
                reload()
            }
        }
    }

    private fun expiredFromRegistry(
        requestId: String,
        force: Boolean = false,
    ) {
        _ui.update { s ->
            val card = s.card
            val live = card?.status == ListApprovalCard.Status.PENDING || (force && card?.status == ListApprovalCard.Status.RUNNING)
            if (card != null && card.request.id == requestId && live) {
                s.copy(card = card.copy(status = ListApprovalCard.Status.EXPIRED))
            } else {
                s
            }
        }
    }

    private suspend fun reload() {
        val rem = withContext(io) { tools.dispatch(ToolNames.LIST_REMINDERS, "{}", CallOrigin.USER) }
        val notes = withContext(io) { loadAllNotes() }
        val exact = runCatching { exactAlarms() }.getOrDefault(false)
        val failed = listOf(rem, notes.result).firstOrNull { !it.ok }
        _ui.update {
            it.copy(
                loading = false,
                reminders = if (rem.ok) parseReminders(rem.data) else it.reminders,
                notes = if (notes.result.ok) notes.rows else it.notes,
                moreNotes = if (notes.result.ok) notes.more else it.moreNotes,
                exactAlarms = exact,
                message = failed?.message ?: it.message,
            )
        }
    }

    private fun parseReminders(data: String?): List<ReminderRow> {
        val arr = data?.let { runCatching { JSONObject(it).optJSONArray("reminders") }.getOrNull() } ?: return emptyList()
        return (0 until arr.length())
            .mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val at = o.optLong("at_epoch_ms", -1).takeIf { it >= 0 } ?: return@mapNotNull null
                // `repeat` is the rule object (or null); older builds sent a string ("none" / "daily" / "weekly").
                val repeatObj = o.opt("repeat") as? JSONObject
                val freq =
                    when (val r = o.opt("repeat")) {
                        is JSONObject -> r.optString("freq", "none")
                        is String -> r.ifBlank { "none" }
                        else -> "none"
                    }
                val days =
                    repeatObj
                        ?.optJSONArray("days")
                        ?.let { arr ->
                            (0 until arr.length())
                                .mapNotNull { i -> arr.optString(i).takeIf { it in WEEK_DAY_WIRES } }
                                .toSet()
                        } ?: emptySet()
                val until = repeatObj?.optString("until", "")?.ifBlank { null }
                val count =
                    if (repeatObj != null && repeatObj.has("count") && !repeatObj.isNull("count")) {
                        repeatObj.optInt("count").takeIf { it > 0 }
                    } else {
                        null
                    }
                val interval = repeatObj?.optInt("interval", 1)?.takeIf { it >= 1 } ?: 1
                val label = o.optString("repeat_label", "").ifBlank { if (freq == "none") "" else freq }
                ReminderRow(
                    id = o.optString("id"),
                    text = o.optString("text"),
                    atMillis = at,
                    whenLabel = whenLabel(at, label),
                    missed = o.optBoolean("missed", false),
                    repeatLabel = repeatPhrase(label),
                    freq = freq,
                    days = days,
                    until = until,
                    count = count,
                    interval = interval,
                    aiWritten = o.optBoolean("ai_written", false),
                )
            }.sortedBy { it.atMillis }
    }

    private class NotesPage(
        val result: ToolResult,
        val rows: List<NoteRow>,
        val more: Int,
    )

    /**
     * Every note, newest first: list_notes pages of [NOTES_PAGE] (its maximum) until `total` is reached, an empty page
     * comes back, or [MAX_NOTE_PAGES] pages were read; anything past that is counted in [RemindersNotesUi.moreNotes]
     * and explained with [moreNotesMessage] (cap stays 2,000 — not raised).
     */
    private suspend fun loadAllNotes(): NotesPage {
        val rows = mutableListOf<NoteRow>()
        var total = 0
        var last: ToolResult? = null
        for (page in 0 until MAX_NOTE_PAGES) {
            val r = tools.dispatch(ToolNames.LIST_NOTES, """{"limit":$NOTES_PAGE,"offset":${page * NOTES_PAGE}}""", CallOrigin.USER)
            last = r
            if (!r.ok) return NotesPage(r, emptyList(), 0)
            val (pageRows, more) = parseNotes(r.data)
            total = pageRows.size + more + page * NOTES_PAGE
            rows += pageRows
            if (pageRows.isEmpty() || rows.size >= total) break
        }
        val distinct = rows.distinctBy { it.id }
        return NotesPage(last!!, distinct, (total - rows.size).coerceAtLeast(0))
    }

    private fun parseNotes(data: String?): Pair<List<NoteRow>, Int> {
        val o = data?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return emptyList<NoteRow>() to 0
        val arr = o.optJSONArray("notes") ?: return emptyList<NoteRow>() to 0
        val rows =
            (0 until arr.length()).mapNotNull { i ->
                val n = arr.optJSONObject(i) ?: return@mapNotNull null
                val body = n.optString("body")
                val title = if (n.isNull("title")) null else n.optString("title").takeIf { it.isNotBlank() }
                val firstLine = body.lineSequence().firstOrNull().orEmpty()
                val rest = if (title == null) body.lines().drop(1).joinToString(" ") else body
                NoteRow(n.optString("id"), title ?: firstLine, oneLine(rest), aiWritten = n.optBoolean("ai_written", false))
            }
        val offset = o.optInt("offset", 0)
        return rows to (o.optInt("total", offset + rows.size) - offset - rows.size).coerceAtLeast(0)
    }

    /** [repeat]: list_reminders' `repeat_label` ("every week on Mon"), or a bare legacy / freq name ("daily"). */
    internal fun whenLabel(
        atMillis: Long,
        repeat: String,
    ): String {
        val zone = clock.zone
        val at = Instant.ofEpochMilli(atMillis).atZone(zone)
        val today = LocalDate.now(clock)
        val time = at.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
        val day =
            when (at.toLocalDate()) {
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> at.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
            }
        val every = repeatPhrase(repeat).let { if (it.isEmpty()) "" else ", $it" }
        return "$day, $time$every"
    }

    companion object {
        /** list_notes' maximum page; the screen reads page after page of this size. */
        const val NOTES_PAGE = 50

        /** At most this many pages are read ([NOTES_SHOWN_CAP] notes). The hard cap is not raised for overflow. */
        const val MAX_NOTE_PAGES = 40

        /** Newest notes the Settings list will load: [NOTES_PAGE] × [MAX_NOTE_PAGES]. */
        const val NOTES_SHOWN_CAP = NOTES_PAGE * MAX_NOTE_PAGES

        /**
         * Honest overflow line when [moreNotes] > 0: the list shows the [NOTES_SHOWN_CAP] most recent notes;
         * the rest are not shown (no load-more; cap unchanged).
         */
        fun moreNotesMessage(moreNotes: Int): String {
            require(moreNotes > 0) { "moreNotesMessage is only for overflow" }
            val cap = "%,d".format(Locale.US, NOTES_SHOWN_CAP)
            return if (moreNotes == 1) {
                "Showing the $cap most recent notes. 1 older note isn't shown."
            } else {
                "Showing the $cap most recent notes. $moreNotes older notes aren't shown."
            }
        }

        /** The edit dialog's repeat choices: wire freq → label. */
        val FREQS: List<Pair<String, String>> =
            listOf(
                "none" to "Doesn't repeat",
                "daily" to "Every day",
                "weekdays" to "Every weekday",
                "weekly" to "Every week",
                "monthly" to "Every month",
            )

        /** Weekly day chips: wire name → short label (same order as the tool). */
        val WEEK_DAYS: List<Pair<String, String>> =
            listOf(
                "MON" to "Mon",
                "TUE" to "Tue",
                "WED" to "Wed",
                "THU" to "Thu",
                "FRI" to "Fri",
                "SAT" to "Sat",
                "SUN" to "Sun",
            )

        val WEEK_DAY_WIRES: Set<String> = WEEK_DAYS.map { it.first }.toSet()

        /** Matches RepeatArg.MAX_COUNT / MAX_UNTIL_YEARS. */
        const val MAX_REPEAT_COUNT = 1000

        private val INTERVAL_UNITS = mapOf("daily" to "days", "weekly" to "weeks", "monthly" to "months")
        const val MAX_UNTIL_YEARS = 10L

        /** Sentinel from [buildRepeatChange]: leave the stored repeat rule alone. */
        internal val UNCHANGED: Any = Object()

        val EDIT_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
        val UNTIL_FORMAT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

        /** "daily" → "every day" etc. for bare names; a full label passes through; "none" / "" → "". */
        internal fun repeatPhrase(repeat: String): String =
            when (repeat) {
                "", "none" -> ""
                "daily" -> "every day"
                "weekdays" -> "every weekday"
                "weekly" -> "every week"
                "monthly" -> "every month"
                else -> repeat
            }

        private fun oneLine(s: String): String {
            val one = s.replace(Regex("\\s+"), " ").trim()
            return if (one.length > 80) one.take(79).trimEnd() + "…" else one
        }

        private fun errorOf(r: ToolResult): String? = r.data?.let { runCatching { JSONObject(it).optString("error") }.getOrNull() }
    }
}
