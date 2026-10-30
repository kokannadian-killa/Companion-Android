package com.kokannadian.companion.app.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R

/** UI-test tags. */
object ListsTags {
    const val CARD = "lists_card"
    const val REMINDERS_EMPTY = "reminders_empty"
    const val NOTES_EMPTY = "notes_empty"
}

/**
 * Reminders & Notes: upcoming reminders (text, time, exact / inexact badge) and notes (title + preview), each with an
 * empty state. Cancel and Delete only *ask*: the Allow / Not now card at the top comes from the shared ToolRegistry.
 * No edit screen yet.
 */
@Composable
fun RemindersNotesScreen(
    ui: RemindersNotesUi,
    onRefresh: () -> Unit,
    onCancelReminder: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    onDismissCard: () -> Unit,
    onClose: () -> Unit,
) {
    val busy = ui.card != null && ui.card.status != ListApprovalCard.Status.EXPIRED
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
                ReminderItem(r, ui.exactAlarms, enabled = !busy) { onCancelReminder(r.id) }
            }
            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SectionTitle("Notes") }
            if (!ui.loading && ui.notes.isEmpty()) {
                item { EmptyLine("No notes yet. Ask me to save a note.", ListsTags.NOTES_EMPTY) }
            }
            items(ui.notes, key = { "n:" + it.id }) { n ->
                NoteItem(n, enabled = !busy) { onDeleteNote(n.id) }
            }
            if (ui.moreNotes > 0) item { EmptyLine("…and ${ui.moreNotes} older notes not shown.", null) }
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
    exact: Boolean,
    enabled: Boolean,
    onCancel: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(r.text, style = MaterialTheme.typography.bodyLarge)
            Text(r.whenLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Exact-alarm access is app-wide: with it every reminder is armed exactly, without it inexactly.
                AssistChip(onClick = {}, label = { Text(if (exact) "Exact" else "Inexact: may be up to ~1 h late") })
                if (r.missed) AssistChip(onClick = {}, label = { Text("Missed: notifications were off") })
            }
        }
        TextButton(
            onClick = onCancel,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "Cancel reminder ${r.text}" },
        ) { Text("Cancel") }
    }
}

@Composable
private fun NoteItem(
    n: NoteRow,
    enabled: Boolean,
    onDelete: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(n.title, style = MaterialTheme.typography.bodyLarge)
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
