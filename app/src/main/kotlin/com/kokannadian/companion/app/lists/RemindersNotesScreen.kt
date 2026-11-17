package com.kokannadian.companion.app.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.actions.reminders.AiWrittenCopy
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.ReminderEditCopy
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy
import com.kokannadian.companion.actions.reminders.RepeatIntervalCopy
import com.kokannadian.companion.actions.reminders.ToolCopy

/** Touch target for the interval − / + buttons (M3's IconButton is 40 dp) and the frequency rows. */
private val MIN_TOUCH = 48.dp

/** UI-test tags. */
object ListsTags {
    const val CARD = "lists_card"
    const val REMINDERS_EMPTY = "reminders_empty"
    const val NOTES_EMPTY = "notes_empty"
    const val REPEAT_LABEL = "reminder_repeat_label"
    const val INTERVAL_FIELD = "reminder_edit_interval"
    const val INTERVAL_MINUS = "reminder_edit_interval_minus"
    const val INTERVAL_PLUS = "reminder_edit_interval_plus"
    const val EDIT_DIALOG = "reminder_edit_dialog"
    const val AI_WRITTEN = "ai_written_label"
    const val EDIT_UNTIL = "reminder_edit_until"
    const val EDIT_COUNT = "reminder_edit_count"
    const val EDIT_DAY_PREFIX = "reminder_edit_day_"
    const val EDIT_DAYS = "reminder_edit_days"
    const val EDIT_TITLE = "reminder_edit_title"
    const val EDIT_TEXT = "reminder_edit_text"
    const val EDIT_TIME = "reminder_edit_time"
    const val EDIT_FREQ_PREFIX = "reminder_edit_freq_"
    const val EDIT_SAVE = "reminder_edit_save"
    const val EDIT_CANCEL = "reminder_edit_cancel"
    const val MORE_NOTES = "notes_more_not_shown"
    const val TITLE = "lists_title"
    const val REFRESH = "lists_refresh"
    const val DONE = "lists_done"
    const val MESSAGE = "lists_message"
    const val REMINDERS_HEADING = "reminders_heading"
    const val NOTES_HEADING = "notes_heading"
    const val CARD_TEXT = "lists_card_text"
    const val CARD_BUTTONS = "lists_card_buttons"
    const val CARD_ALLOW = "lists_card_allow"
    const val CARD_NOT_NOW = "lists_card_not_now"
    const val CARD_DISMISS = "lists_card_dismiss"
    const val REMINDER_PREFIX = "reminder_row_"
    const val WHEN_PREFIX = "reminder_when_"
    const val BADGE_ALARM = "reminder_badge_alarm"
    const val BADGE_MISSED = "reminder_badge_missed"
    const val EDIT_PREFIX = "reminder_edit_button_"
    const val SKIP_PREFIX = "reminder_skip_next_"
    const val CANCEL_PREFIX = "reminder_cancel_"
    const val NOTE_PREFIX = "note_row_"
    const val DELETE_NOTE_PREFIX = "note_delete_"
}

/**
 * "Written by <companion> (AI)" under a reminder or note the model wrote (EU-AI-OUTPUT-MARKING-SPEC E1); a screen
 * reader hears "Written by <companion>, your AI companion" instead. Blank name: the [AiWrittenCopy] fallbacks.
 */
@Composable
private fun AiWrittenLabel(companionName: String) {
    val res = LocalResources.current
    val a11y = AiWrittenCopy.a11y(res, companionName)
    val label = AiWrittenCopy.label(res, companionName)
    Text(
        label,
        // TalkBack reads the content description when there is one; the text stays in semantics for tests.
        modifier =
            Modifier.testTag(ListsTags.AI_WRITTEN).clearAndSetSemantics {
                contentDescription = a11y
                text = AnnotatedString(label)
            },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Reminders & Notes: upcoming reminders (text, time, exact / inexact badge) and notes (title + preview), each with an
 * empty state. A repeating reminder shows its rule ("Repeats every week on Mon, Fri"). Edit (dialog: text, time,
 * repeat), Skip next (repeating), Delete and note Delete only *ask*: the Allow / Not now card at the top comes from
 * the shared ToolRegistry, the same approval flow as the chat (edit_reminder's card shows old → new).
 *
 * Copy comes from :actions ([RemindersScreenCopy]; EN + FR, FR pending native review). The tools' result lines, the
 * card's request summary and the repeat rule come from the tools' typed display text, written by [ToolCopy] in the
 * device language; anything without one (older data, a line ToolCopy doesn't cover) falls back to the tools' English.
 * The model-facing tool text is not touched. TalkBack: the title and the two
 * section titles are headings; every button is at least 48 dp tall and names its item ("Edit reminder call mom");
 * the exact / inexact / missed badges are plain text, not buttons; the card and the message line are polite live
 * regions, so they are read out when they appear or change.
 */
@Composable
fun RemindersNotesScreen(
    ui: RemindersNotesUi,
    onRefresh: () -> Unit,
    onCancelReminder: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onSkipNextReminder: (String) -> Unit = {},
    onEditReminder: (row: ReminderRow, edit: ReminderEditValues) -> Unit = { _, _ -> },
    editTimeText: (ReminderRow) -> String = { "" },
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    onDismissCard: () -> Unit,
    onClose: () -> Unit,
    /** The active companion's saved display name, for the "Written by …" label ("" = the generic fallback). */
    companionName: String = "",
) {
    val res = LocalResources.current
    val busy = ui.card != null && ui.card.status != ListApprovalCard.Status.EXPIRED
    var editing by remember { mutableStateOf<ReminderRow?>(null) }
    editing?.let { row ->
        EditReminderDialog(
            row = row,
            initialTime = editTimeText(row),
            onSave = { edit ->
                editing = null
                onEditReminder(row, edit)
            },
            onDismiss = { editing = null },
        )
    }
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                RemindersScreenCopy.title(res),
                Modifier.weight(1f).testTag(ListsTags.TITLE).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(
                onClick = onRefresh,
                modifier =
                    Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.REFRESH).semantics {
                        contentDescription =
                            RemindersScreenCopy.refreshA11y(res)
                    },
            ) { Text(RemindersScreenCopy.refresh(res)) }
            TextButton(
                onClick = onClose,
                modifier =
                    Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.DONE).semantics {
                        contentDescription =
                            RemindersScreenCopy.doneA11y(res)
                    },
            ) { Text(RemindersScreenCopy.done(res)) }
        }
        ui.card?.let { ApprovalCardView(it, onAllow, onNotNow, onDismissCard) }
        ui.message?.let {
            // Announced when it appears or changes (validation errors, "Okay, nothing changed.", tool results).
            Text(
                RemindersScreenCopy.message(res, it),
                modifier = Modifier.testTag(ListsTags.MESSAGE).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { SectionTitle(RemindersScreenCopy.remindersHeading(res), ListsTags.REMINDERS_HEADING) }
            if (!ui.loading && ui.reminders.isEmpty()) {
                item { EmptyLine(RemindersScreenCopy.remindersEmpty(res), ListsTags.REMINDERS_EMPTY) }
            }
            items(ui.reminders, key = { "r:" + it.id }) { r ->
                ReminderItem(
                    r,
                    companionName,
                    ui.exactAlarms,
                    enabled = !busy,
                    onEdit = { editing = r },
                    onSkipNext = { onSkipNextReminder(r.id) },
                    onCancel = { onCancelReminder(r.id) },
                )
            }
            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SectionTitle(RemindersScreenCopy.notesHeading(res), ListsTags.NOTES_HEADING) }
            if (!ui.loading && ui.notes.isEmpty()) {
                item { EmptyLine(RemindersScreenCopy.notesEmpty(res), ListsTags.NOTES_EMPTY) }
            }
            items(ui.notes, key = { "n:" + it.id }) { n ->
                NoteItem(n, companionName, enabled = !busy) { onDeleteNote(n.id) }
            }
            if (ui.moreNotes > 0) {
                item {
                    EmptyLine(
                        RemindersScreenCopy.moreNotes(res, ui.moreNotes, RemindersNotesViewModel.NOTES_SHOWN_CAP),
                        ListsTags.MORE_NOTES,
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovalCardView(
    card: ListApprovalCard,
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    val res = LocalResources.current
    val expired = card.status == ListApprovalCard.Status.EXPIRED
    Card(
        // TalkBack announces the card when it appears or turns expired.
        Modifier.fillMaxWidth().testTag(ListsTags.CARD).semantics { liveRegion = LiveRegionMode.Polite },
        colors =
            CardDefaults.cardColors(
                containerColor = if (expired) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.secondaryContainer,
            ),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (expired) {
                Text(
                    RemindersScreenCopy.expired(res, ToolCopy.summary(res, card.request)),
                    modifier = Modifier.testTag(ListsTags.CARD_TEXT),
                )
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.CARD_DISMISS)) {
                    Text(RemindersScreenCopy.dismiss(res))
                }
            } else {
                Text(
                    RemindersScreenCopy.quickCheck(res, ToolCopy.summary(res, card.request)),
                    modifier = Modifier.testTag(ListsTags.CARD_TEXT),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                // FlowRow: at 320 dp French "Autoriser" + "Pas maintenant" may not fit on one line, so the second
                // button wraps under the first instead of being squeezed or clipped.
                FlowRow(
                    modifier = Modifier.testTag(ListsTags.CARD_BUTTONS),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val running = card.status == ListApprovalCard.Status.RUNNING
                    Button(
                        onClick = onAllow,
                        enabled = !running,
                        modifier = Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.CARD_ALLOW),
                    ) { Text(RemindersScreenCopy.allow(res)) }
                    OutlinedButton(
                        onClick = onNotNow,
                        enabled = !running,
                        modifier = Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.CARD_NOT_NOW),
                    ) { Text(RemindersScreenCopy.notNow(res)) }
                }
            }
        }
    }
}

@Composable
private fun ReminderItem(
    r: ReminderRow,
    companionName: String,
    exact: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onSkipNext: () -> Unit,
    onCancel: () -> Unit,
) {
    val res = LocalResources.current
    // The tool's typed rule in the device language; older data without it: the label as the tool wrote it.
    val phrase =
        r.repeatDisplay?.let { ToolCopy.render(res, it) }?.takeIf { it.isNotEmpty() }
            ?: RemindersScreenCopy.repeatPhrase(res, r.repeatLabel, r.freq)
    Column(Modifier.fillMaxWidth().testTag(ListsTags.REMINDER_PREFIX + r.id)) {
        Text(r.text, style = MaterialTheme.typography.bodyLarge)
        if (r.aiWritten) AiWrittenLabel(companionName)
        Text(
            RemindersScreenCopy.whenLabel(res, r.whenAt, phrase),
            modifier = Modifier.testTag(ListsTags.WHEN_PREFIX + r.id),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (r.repeating && phrase.isNotEmpty()) {
            Text(
                RemindersScreenCopy.repeats(res, phrase),
                modifier = Modifier.testTag(ListsTags.REPEAT_LABEL),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Exact-alarm access is app-wide: with it every reminder is armed exactly, without it inexactly.
            // Badges, not buttons: no click action or button role for TalkBack, just the text.
            Badge(if (exact) RemindersScreenCopy.exact(res) else RemindersScreenCopy.inexact(res), ListsTags.BADGE_ALARM)
            if (r.missed) Badge(RemindersScreenCopy.missed(res), ListsTags.BADGE_MISSED)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(
                onClick = onEdit,
                enabled = enabled,
                modifier =
                    Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.EDIT_PREFIX + r.id).semantics {
                        contentDescription = RemindersScreenCopy.editA11y(res, r.text)
                    },
            ) { Text(RemindersScreenCopy.edit(res)) }
            if (r.repeating) {
                TextButton(
                    onClick = onSkipNext,
                    enabled = enabled,
                    modifier =
                        Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.SKIP_PREFIX + r.id).semantics {
                            contentDescription = RemindersScreenCopy.skipNextA11y(res, r.text)
                        },
                ) { Text(RemindersScreenCopy.skipNext(res)) }
            }
            val cancelA11y =
                if (r.repeating) {
                    RemindersScreenCopy.deleteAllA11y(
                        res,
                        r.text,
                    )
                } else {
                    RemindersScreenCopy.cancelA11y(res, r.text)
                }
            TextButton(
                onClick = onCancel,
                enabled = enabled,
                modifier =
                    Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.CANCEL_PREFIX + r.id).semantics {
                        contentDescription =
                            cancelA11y
                    },
            ) { Text(if (r.repeating) RemindersScreenCopy.deleteAll(res) else RemindersScreenCopy.cancel(res)) }
        }
    }
}

/** A read-only badge (exact / inexact alarms, missed): an AssistChip's look without its click action or role. */
@Composable
private fun Badge(
    label: String,
    tag: String,
) {
    AssistChip(
        onClick = {},
        label = { Text(label) },
        modifier =
            Modifier.testTag(tag).clearAndSetSemantics {
                text = AnnotatedString(label)
            },
    )
}

/**
 * Edit: text, time, frequency with its interval ([IntervalStepper]), and (when weekly/repeating) days / until / count.
 * Save only asks; nothing changes here. Save is off while the interval isn't a number in range.
 *
 * Copy comes from :actions ([ReminderEditCopy], [RepeatIntervalCopy]; EN + FR, FR pending native review). TalkBack: the
 * title and the "Repeat" / "On these days" labels are headings; the frequency rows are one radio group (48 dp rows,
 * "Selected" / "Not selected"); each day chip reads its full name ("Monday") and state, with M3's 48 dp touch target;
 * fields read their labels, Save / Cancel their text.
 *
 * [asDialog] = false lays out the same title, fields and buttons in place (no dialog window). That is only for
 * Robolectric UI tests, where an OutlinedTextField inside an AlertDialog window never goes idle.
 */
@Composable
internal fun EditReminderDialog(
    row: ReminderRow,
    initialTime: String,
    onSave: (ReminderEditValues) -> Unit,
    onDismiss: () -> Unit,
    asDialog: Boolean = true,
) {
    var text by remember(row.id) { mutableStateOf(row.text) }
    var time by remember(row.id) { mutableStateOf(initialTime) }
    var freq by remember(row.id) { mutableStateOf(row.freq) }
    var days by remember(row.id) { mutableStateOf(row.days) }
    var until by remember(row.id) { mutableStateOf(row.until.orEmpty()) }
    var count by remember(row.id) { mutableStateOf(row.count?.toString().orEmpty()) }
    var interval by remember(row.id) { mutableStateOf(row.interval.toString()) }
    val intervalOk = ReminderIntervalInput.maxFor(freq) == null || ReminderIntervalInput.parse(interval, freq) != null
    val res = LocalResources.current
    val title: @Composable () -> Unit = {
        Text(ReminderEditCopy.title(res), modifier = Modifier.testTag(ListsTags.EDIT_TITLE).semantics { heading() })
    }
    val fields: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(ReminderEditCopy.textLabel(res)) },
                singleLine = false,
                modifier = Modifier.testTag(ListsTags.EDIT_TEXT),
            )
            OutlinedTextField(
                value = time,
                onValueChange = { time = it },
                label = { Text(ReminderEditCopy.timeLabel(res)) },
                singleLine = true,
                modifier = Modifier.testTag(ListsTags.EDIT_TIME),
            )
            Text(
                ReminderEditCopy.repeatHeading(res),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { heading() },
            )
            Column(Modifier.selectableGroup()) {
                for (wire in RemindersNotesViewModel.FREQS) {
                    val label = ReminderEditCopy.freqLabel(res, wire) ?: continue
                    val on = freq == wire
                    val state = ReminderEditCopy.selectedState(res, on)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = MIN_TOUCH)
                            .testTag(ListsTags.EDIT_FREQ_PREFIX + wire)
                            .selectable(
                                selected = on,
                                onClick = {
                                    freq = wire
                                    if (wire != "weekly") days = emptySet()
                                    interval = ReminderIntervalInput.onFrequencyChange(interval, wire)
                                },
                                role = Role.RadioButton,
                            ).semantics { stateDescription = state },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = on, onClick = null)
                        Text(label, Modifier.padding(start = 8.dp))
                    }
                }
            }
            IntervalStepper(freq, interval) { interval = it }
            if (freq == "weekly") {
                Text(
                    ReminderEditCopy.daysHeading(res),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.semantics { heading() },
                )
                // FlowRow again since #345 aligned Compose (BOM 2025.08.00: compile and APK both foundation-layout
                // 1.9.0). Before that it hit NoSuchMethodError on open, so #343 used plain rows of four chips.
                FlowRow(
                    modifier = Modifier.testTag(ListsTags.EDIT_DAYS),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (wire in RemindersNotesViewModel.WEEK_DAYS) {
                        val short = ReminderEditCopy.dayShort(res, wire) ?: continue
                        val full = ReminderEditCopy.dayFull(res, wire) ?: short
                        val on = wire in days
                        val state = ReminderEditCopy.selectedState(res, on)
                        FilterChip(
                            selected = on,
                            onClick = { days = if (on) days - wire else days + wire },
                            label = { Text(short) },
                            modifier =
                                Modifier.testTag(ListsTags.EDIT_DAY_PREFIX + wire).semantics {
                                    contentDescription = full
                                    stateDescription = state
                                },
                        )
                    }
                }
                Text(
                    ReminderEditCopy.daysHint(res),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (freq != "none") {
                OutlinedTextField(
                    value = until,
                    onValueChange = { until = it },
                    label = { Text(ReminderEditCopy.untilLabel(res)) },
                    singleLine = true,
                    modifier = Modifier.testTag(ListsTags.EDIT_UNTIL),
                )
                OutlinedTextField(
                    value = count,
                    onValueChange = { count = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text(ReminderEditCopy.countLabel(res)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag(ListsTags.EDIT_COUNT),
                )
            }
        }
    }
    val confirm: @Composable () -> Unit = {
        Button(
            onClick = {
                onSave(
                    ReminderEditValues(
                        text = text,
                        atLocal = time,
                        freq = freq,
                        days = if (freq == "weekly") days else emptySet(),
                        until = if (freq == "none") "" else until,
                        count = if (freq == "none") "" else count,
                        interval = if (ReminderIntervalInput.maxFor(freq) == null) "" else interval,
                    ),
                )
            },
            enabled = text.isNotBlank() && intervalOk,
            modifier = Modifier.testTag(ListsTags.EDIT_SAVE),
        ) { Text(ReminderEditCopy.save(res)) }
    }
    val dismiss: @Composable () -> Unit = {
        TextButton(onClick = onDismiss, modifier = Modifier.testTag(ListsTags.EDIT_CANCEL)) { Text(ReminderEditCopy.cancel(res)) }
    }
    if (asDialog) {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.testTag(ListsTags.EDIT_DIALOG),
            title = title,
            text = fields,
            confirmButton = confirm,
            dismissButton = dismiss,
        )
    } else {
        Column(Modifier.testTag(ListsTags.EDIT_DIALOG).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title()
            fields()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dismiss()
                confirm()
            }
        }
    }
}

/**
 * "Every [−] 2 [+] weeks" for daily / weekly / monthly (nothing for "doesn't repeat" and weekdays). The field takes
 * digits; − and + step within [ReminderIntervalInput] limits and are disabled at the ends. TalkBack: the field's state
 * is "Repeat every 2 weeks" (or the range error), the buttons are 48 dp buttons named "Fewer / More weeks between
 * reminders", and their "−" / "+" glyphs are hidden from it.
 */
@Composable
private fun IntervalStepper(
    freq: String,
    text: String,
    onText: (String) -> Unit,
) {
    val f = Freq.fromWire(freq) ?: return
    val unit = RepeatIntervalCopy.unitFor(f) ?: return
    val max = ReminderIntervalInput.maxFor(freq) ?: return
    val res = LocalResources.current
    val value = ReminderIntervalInput.parse(text, freq)
    val shown = value ?: 1
    val error = RepeatIntervalCopy.outOfRange(res, max)
    val fewer = RepeatIntervalCopy.fewer(res, unit)
    val more = RepeatIntervalCopy.more(res, unit)
    val state = value?.let { RepeatIntervalCopy.state(res, unit, it) } ?: error
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(
            onClick = { onText(ReminderIntervalInput.step(text, -1, freq)) },
            enabled = value == null || value > 1,
            modifier = Modifier.size(MIN_TOUCH).testTag(ListsTags.INTERVAL_MINUS).semantics { contentDescription = fewer },
        ) { Text("−", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {}) }
        OutlinedTextField(
            value = text,
            onValueChange = { onText(ReminderIntervalInput.sanitize(it)) },
            label = { Text(RepeatIntervalCopy.label(res, unit, shown)) },
            suffix = { Text(RepeatIntervalCopy.unitWord(res, unit, shown)) },
            singleLine = true,
            isError = value == null,
            supportingText = if (value == null) ({ Text(error) }) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier =
                Modifier
                    .width(160.dp)
                    .testTag(ListsTags.INTERVAL_FIELD)
                    .semantics { stateDescription = state },
        )
        IconButton(
            onClick = { onText(ReminderIntervalInput.step(text, 1, freq)) },
            enabled = value == null || value < max,
            modifier = Modifier.size(MIN_TOUCH).testTag(ListsTags.INTERVAL_PLUS).semantics { contentDescription = more },
        ) { Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {}) }
    }
}

@Composable
private fun NoteItem(
    n: NoteRow,
    companionName: String,
    enabled: Boolean,
    onDelete: () -> Unit,
) {
    val res = LocalResources.current
    Row(Modifier.fillMaxWidth().testTag(ListsTags.NOTE_PREFIX + n.id), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(n.title, style = MaterialTheme.typography.bodyLarge)
            if (n.aiWritten) AiWrittenLabel(companionName)
            if (n.preview.isNotEmpty()) {
                Text(n.preview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(
            onClick = onDelete,
            enabled = enabled,
            modifier =
                Modifier.heightIn(min = MIN_TOUCH).testTag(ListsTags.DELETE_NOTE_PREFIX + n.id).semantics {
                    contentDescription = RemindersScreenCopy.deleteNoteA11y(res, n.title)
                },
        ) { Text(RemindersScreenCopy.deleteNote(res)) }
    }
}

@Composable
private fun SectionTitle(
    text: String,
    tag: String,
) = Text(text, modifier = Modifier.testTag(tag).semantics { heading() }, style = MaterialTheme.typography.titleMedium)

@Composable
private fun EmptyLine(
    text: String,
    tag: String?,
) = Text(
    text,
    modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
