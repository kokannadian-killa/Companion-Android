package com.kokannadian.companion.app.report

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.chat.report.ChatReport
import com.kokannadian.companion.chat.report.ReplyContext
import com.kokannadian.companion.chat.report.ReportCategory
import com.kokannadian.companion.chat.report.ReportEmail
import com.kokannadian.companion.chat.report.ReportForm
import com.kokannadian.companion.chat.report.ReportsRepository
import com.kokannadian.companion.chat.report.SaveResult
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** What is being reported: an AI bubble ([messageId] set) or a general problem from Settings (empty [replyText]). */
data class ReportTarget(
    val messageId: Long?,
    val replyText: String,
    val context: ReplyContext,
) {
    companion object {
        const val MODEL_GENERAL = "general"

        fun general() = ReportTarget(null, "", ReplyContext(null, null, MODEL_GENERAL))
    }
}

@StringRes
fun categoryLabel(c: ReportCategory): Int =
    when (c) {
        ReportCategory.SEXUAL -> R.string.report_category_sexual
        ReportCategory.HATEFUL -> R.string.report_category_hateful
        ReportCategory.HARMFUL -> R.string.report_category_harmful
        ReportCategory.MANIPULATIVE -> R.string.report_category_manipulative
        ReportCategory.INACCURATE -> R.string.report_category_inaccurate
        ReportCategory.OTHER -> R.string.report_category_other
    }

/** The developer address, or null while strings.xml still has the empty placeholder (docs/REPORTING.md §11.1). */
@Composable
fun reportEmailAddress(): String? = stringResource(R.string.report_email).trim().ifEmpty { null }

/**
 * Report sheet → "saved" confirmation → optional send preview. Local only; nothing leaves the phone unless the user
 * taps "Open email app" and then sends from their own email app.
 */
@Composable
fun ReportFlow(
    target: ReportTarget,
    repo: ReportsRepository,
    companionName: String,
    onHideReply: (Long) -> Unit,
    onClose: () -> Unit,
) {
    var saved by remember(target) { mutableStateOf<ChatReport?>(null) }
    var preview by remember(target) { mutableStateOf<ChatReport?>(null) }
    val p = preview
    val s = saved
    when {
        p != null -> SendPreview(p, companionName, repo, onClose = onClose)
        s != null -> SavedDialog(companionName, onSend = { preview = s }, onDone = onClose)
        else ->
            ReportSheet(target, repo, onCancel = onClose) { report, hide ->
                if (hide && target.messageId != null) onHideReply(target.messageId)
                saved = report
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportSheet(
    target: ReportTarget,
    repo: ReportsRepository,
    onCancel: () -> Unit,
    onSaved: (ChatReport, Boolean) -> Unit,
) {
    var form by remember(target) { mutableStateOf(ReportForm(target.replyText, target.context.promptText)) }
    var capReached by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onCancel, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("report-sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val title =
                if (target.messageId == null &&
                    target.replyText.isEmpty()
                ) {
                    R.string.report_general_title
                } else {
                    R.string.report_sheet_title
                }
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.report_sheet_subtitle), style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.selectableGroup()) {
                ReportCategory.entries.forEach { c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = form.category == c, role = Role.RadioButton) { form = form.copy(category = c) }
                            .testTag("report-category-${c.name}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = form.category == c, onClick = null)
                        Text(stringResource(categoryLabel(c)), Modifier.padding(start = 12.dp))
                    }
                }
            }
            OutlinedTextField(
                form.note,
                { form = form.withNote(it) },
                Modifier.fillMaxWidth().testTag("report-note"),
                label = { Text(stringResource(if (form.noteRequired) R.string.report_note_required else R.string.report_note_optional)) },
                supportingText = { Text(stringResource(R.string.report_note_counter, form.note.length, ChatReport.MAX_NOTE_CHARS)) },
                minLines = 2,
            )
            val prompt = target.context.promptText
            if (!prompt.isNullOrBlank()) {
                CheckRow(R.string.report_include_prompt, form.includePrompt, "report-include-prompt") {
                    form = form.copy(includePrompt = it)
                }
                Text(
                    prompt,
                    Modifier.padding(start = 48.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (target.messageId != null) {
                CheckRow(R.string.report_hide_reply, form.hideReply, "report-hide-reply") { form = form.copy(hideReply = it) }
            }
            if (capReached) Text(stringResource(R.string.report_cap_reached), color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            when (val r = repo.save(form, target.context)) {
                                is SaveResult.Saved -> onSaved(r.report, form.hideReply)
                                is SaveResult.CapReached -> capReached = true
                                null -> Unit
                            }
                        }
                    },
                    enabled = form.canSave,
                    modifier = Modifier.testTag("report-save"),
                ) { Text(stringResource(R.string.report_save)) }
                OutlinedButton(onClick = onCancel) { Text(stringResource(R.string.report_cancel)) }
            }
        }
    }
}

@Composable
private fun CheckRow(
    @StringRes label: Int,
    checked: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(stringResource(label), Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun SavedDialog(
    companionName: String,
    onSend: () -> Unit,
    onDone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDone,
        text = { Text(stringResource(R.string.report_saved, companionName), Modifier.testTag("report-saved")) },
        confirmButton = { TextButton(onClick = onSend) { Text(stringResource(R.string.report_send_to_developer)) } },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.report_done)) } },
    )
}

/** "Send this report?": shows exactly the text that goes into EXTRA_TEXT, then launches the user's email app. */
@Composable
fun SendPreview(
    report: ChatReport,
    companionName: String,
    repo: ReportsRepository,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appName = stringResource(R.string.app_name)
    val to = reportEmailAddress()
    val email = remember(report, appName) { ReportEmail.compose(report, appName) }
    val spec = EmailIntentSpec(to, email.subject, email.body)
    val chooser = stringResource(R.string.report_share_chooser)
    var copiedNote by remember { mutableStateOf<String?>(null) }
    val copiedWithAddress = stringResource(R.string.report_copied_fallback, to.orEmpty())
    val copiedNoAddress = stringResource(R.string.report_copied_fallback_no_address)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
                    .testTag("report-preview"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.report_preview_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.report_preview_body, companionName))
                Text(
                    if (to != null) stringResource(R.string.report_preview_to, to) else stringResource(R.string.report_preview_no_address),
                    style = MaterialTheme.typography.bodySmall,
                )
                Card(Modifier.fillMaxWidth()) {
                    SelectionContainer {
                        Text(email.body, Modifier.padding(12.dp).testTag("report-preview-text"), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    pluralStringResource(R.plurals.report_preview_cap, ReportEmail.MAX_BODY_CHARS, ReportEmail.MAX_BODY_CHARS),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.report_preview_next_label), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.report_preview_next, companionName))
                copiedNote?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val outcome = ReportSender.send(context, spec, chooser)
                        if (outcome.launched) {
                            scope.launch {
                                repo.markOpenedInEmail(report.id)
                                onClose()
                            }
                        } else {
                            copiedNote = if (to != null) copiedWithAddress else copiedNoAddress
                        }
                    }) { Text(stringResource(R.string.report_open_email)) }
                    OutlinedButton(onClick = onClose) { Text(stringResource(R.string.report_back)) }
                }
            }
        }
    }
}

/** Settings › Safety & reports: report a problem, saved reports (list, view, send, delete) and delete all. */
@Composable
fun SafetyReportsPage(
    companionName: String,
    repo: ReportsRepository,
    backend: ChatBackendKind = ChatBuild.backendKind,
) {
    val reports by repo.reports.collectAsState()
    val scope = rememberCoroutineScope()
    var general by remember { mutableStateOf(false) }
    var openId by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf<ChatReport?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    val open = openId?.let { id -> reports.firstOrNull { it.id == id } }
    if (open != null) {
        BackHandler { openId = null }
        ReportDetail(open, companionName, onSend = { sending = open }, onDelete = {
            scope.launch { repo.delete(open.id) }
            openId = null
        })
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("safety-reports")) {
            // Release builds (the model) keep report_safety_intro word for word; a test build where Echo answers says so.
            val intro =
                if (backend == ChatBackendKind.PLACEHOLDER) R.string.report_safety_intro_placeholder else R.string.report_safety_intro
            Text(stringResource(intro, companionName), style = MaterialTheme.typography.bodyMedium)
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { general = true }
                    .padding(vertical = 8.dp),
            ) {
                Text(stringResource(R.string.report_problem_entry), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.report_problem_entry_subtitle), style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.report_saved_reports), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (reports.isNotEmpty()) {
                    TextButton(onClick = { confirmDeleteAll = true }, modifier = Modifier.testTag("report-delete-all")) {
                        Text(stringResource(R.string.report_delete_all))
                    }
                }
            }
            if (reports.isEmpty()) {
                Text(stringResource(R.string.report_empty, companionName), Modifier.testTag("report-empty"))
            } else {
                reports.forEach { r -> ReportRow(r) { openId = r.id } }
            }
            Text(
                stringResource(R.string.report_storage_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (general) {
        ReportFlow(ReportTarget.general(), repo, companionName, onHideReply = {}) { general = false }
    }
    sending?.let { r -> SendPreview(r, companionName, repo) { sending = null } }
    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            text = { Text(stringResource(R.string.report_delete_all_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repo.deleteAll() }
                    confirmDeleteAll = false
                }) { Text(stringResource(R.string.report_delete_all_button)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text(stringResource(R.string.report_cancel)) } },
        )
    }
}

private fun formatTime(millis: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

@Composable
private fun ReportRow(
    r: ChatReport,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("report-row"),
    ) {
        Text(formatTime(r.createdAtMillis) + " · " + stringResource(categoryLabel(r.category)), style = MaterialTheme.typography.titleSmall)
        Text(
            if (r.isGeneral) stringResource(R.string.report_no_reply_text) else r.replyText.lineSequence().first(),
            maxLines = 1,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(if (r.sentAtMillis != null) R.string.report_status_opened else R.string.report_status_saved),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReportDetail(
    r: ChatReport,
    companionName: String,
    onSend: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("report-detail")) {
        Text(stringResource(R.string.report_detail_title), style = MaterialTheme.typography.titleMedium)
        Text(formatTime(r.createdAtMillis) + " · " + stringResource(categoryLabel(r.category)))
        Text(
            stringResource(if (r.sentAtMillis != null) R.string.report_status_opened else R.string.report_status_saved),
            style = MaterialTheme.typography.labelSmall,
        )
        Text(stringResource(R.string.report_detail_reply, companionName), style = MaterialTheme.typography.titleSmall)
        Text(if (r.isGeneral) stringResource(R.string.report_no_reply_text) else r.replyText)
        Text(stringResource(R.string.report_detail_prompt), style = MaterialTheme.typography.titleSmall)
        Text(r.promptText ?: stringResource(R.string.report_detail_prompt_not_included))
        r.note?.let {
            Text(stringResource(R.string.report_detail_note), style = MaterialTheme.typography.titleSmall)
            Text(it)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSend) { Text(stringResource(R.string.report_send_to_developer)) }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.testTag("report-delete"),
            ) { Text(stringResource(R.string.report_delete)) }
        }
    }
}
