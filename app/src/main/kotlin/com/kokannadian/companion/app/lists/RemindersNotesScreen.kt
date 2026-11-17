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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.actions.reminders.AiWrittenCopy
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.ReminderEditCopy
import com.kokannadian.companion.actions.reminders.RepeatIntervalCopy
import com.kokannadian.companion.app.permissions.PermissionCopy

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
            Text("Reminders & Notes", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onRefresh) { Text("Refresh") }
            TextButton(onClick = onClose) { Text("Done") }
        }
        ui.card?.let { ApprovalCardView(it, onAllow, onNotNow, onDismissCard) }
        ui.message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { SectionTitle("Upcoming reminders") }
            if (!ui.loading && ui.reminders.isEmpty()) {
                item { EmptyLine("No reminders set. Ask me to remind you about something.", ListsTags.REMINDERS_EMPTY) }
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
            item { SectionTitle("Notes") }
            if (!ui.loading && ui.notes.isEmpty()) {
                item { EmptyLine("No notes yet. Ask me to save a note.", ListsTags.NOTES_EMPTY) }
            }
            items(ui.notes, key = { "n:" + it.id }) { n ->
                NoteItem(n, companionName, enabled = !busy) { onDeleteNote(n.id) }
            }
            if (ui.moreNotes > 0) item { EmptyLine(RemindersNotesViewModel.moreNotesMessage(ui.moreNotes), ListsTags.MORE_NOTES) }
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
    val expired = card.status == ListApprovalCard.Status.EXPIRED
    Card(
        Modifier.fillMaxWidth().testTag(ListsTags.CARD),
        colors =
            CardDefaults.cardColors(
                containerColor = if (expired) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.secondaryContainer,
            ),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (expired) {
                Text("That request expired after 2 minutes, so I didn't ${card.request.summary}. Nothing changed.")
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            } else {
                Text("Quick check: ${card.request.summary}?", color = MaterialTheme.colorScheme.onSecondaryContainer)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val running = card.status == ListApprovalCard.Status.RUNNING
                    Button(onClick = onAllow, enabled = !running) { Text(stringResource(R.string.approval_allow)) }
                    OutlinedButton(onClick = onNotNow, enabled = !running) { Text(stringResource(R.string.approval_not_now)) }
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
    Column(Modifier.fillMaxWidth()) {
        Text(r.text, style = MaterialTheme.typography.bodyLarge)
        if (r.aiWritten) AiWrittenLabel(companionName)
        Text(r.whenLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (r.repeating && r.repeatLabel.isNotEmpty()) {
            Text(
                "Repeats ${r.repeatLabel}",
                modifier = Modifier.testTag(ListsTags.REPEAT_LABEL),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Exact-alarm access is app-wide: with it every reminder is armed exactly, without it inexactly.
            AssistChip(onClick = {}, label = { Text(if (exact) "Exact" else "Inexact: ${PermissionCopy.INEXACT_DELAY}") })
            if (r.missed) AssistChip(onClick = {}, label = { Text("Missed: notifications were off") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(
                onClick = onEdit,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = "Edit reminder ${r.text}" },
            ) { Text("Edit") }
            if (r.repeating) {
                TextButton(
                    onClick = onSkipNext,
                    enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = "Skip the next reminder ${r.text}" },
                ) { Text("Skip next") }
            }
            TextButton(
                onClick = onCancel,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = "Cancel reminder ${r.text}" },
            ) { Text(if (r.repeating) "Delete all" else "Cancel") }
        }
    }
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
            label = { Text(RepeatIntervalCopy.label(res, unit)) },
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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
            modifier = Modifier.semantics { contentDescription = "Delete note ${n.title}" },
        ) { Text("Delete") }
    }
}

@Composable
private fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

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
