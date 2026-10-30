package com.kokannadian.companion.app.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.app.BuildInfo
import com.kokannadian.companion.app.report.ReportFlow
import com.kokannadian.companion.app.report.ReportTarget
import com.kokannadian.companion.app.report.ReportableBubble
import com.kokannadian.companion.app.settings.SettingsScreen
import com.kokannadian.companion.avatar.AvatarView
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.report.ReplyContext
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(vm: ChatViewModel) {
    val state by vm.state.collectAsState()
    val name by vm.companionName.collectAsState()
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<ReportTarget?>(null) }
    val listState = rememberLazyListState()

    // An unanswered approval card expires after 2 minutes (the registry's TTL): counts as denied.
    val card = state.pending as? PendingAction.Confirm
    LaunchedEffect(card?.request?.id) {
        val req = card?.request ?: return@LaunchedEffect
        delay((req.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0))
        vm.expireStaleApproval()
    }

    if (showSettings) {
        SettingsScreen(name, vm.reports, onRename = vm::rename, onResetName = vm::resetName) { showSettings = false }
        return
    }

    LaunchedEffect(
        state.messages.size,
        state.messages
            .lastOrNull()
            ?.text
            ?.length,
    ) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { showSettings = true }) { Text("Settings") }
        }
        AvatarView(state.avatar, Modifier.semantics { contentDescription = "$name avatar" })
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
            if (state.messages.isEmpty()) {
                // The opening line is Maya talking too, so it's reportable like any reply.
                val hello = UiMessage(GREETING_ID, fromUser = false, text = "Hi! I'm $name. What's on your mind?")
                item {
                    ReportableBubble(hello, onReport = {
                        reporting = ReportTarget(null, hello.text, ReplyContext(null, "Allow", ReplyContext.MODEL_PERSONA))
                    }, onShowHidden = {})
                }
            }
            items(state.messages, key = { it.id }) { m ->
                ReportableBubble(
                    m,
                    onReport = {
                        val ctx = vm.replyContext(m.id) ?: ReplyContext(null, null, ReplyContext.MODEL_PERSONA)
                        reporting = ReportTarget(m.id, m.text, ctx)
                    },
                    onShowHidden = { vm.setReplyHidden(m.id, false) },
                )
            }
        }
        state.pending?.let { PendingCard(it, vm) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Say something") })
            Button(
                onClick = {
                    val text = input.trim()
                    if (text.isEmpty()) return@Button
                    input = ""
                    vm.send(text)
                },
                enabled = !state.busy,
                modifier = Modifier.padding(start = 8.dp),
            ) { Text("Send") }
        }
        Text(
            BuildInfo.aboutLine(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TIME),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    reporting?.let { t ->
        ReportFlow(t, vm.reports, name, onHideReply = { vm.setReplyHidden(it, true) }) { reporting = null }
    }
}

/** Id of the empty-chat greeting bubble (not a controller message). */
private const val GREETING_ID = -1L

/** Allow/Deny approval card for state-changing tools; Allow/Not now for Android permission prompts. */
@Composable
private fun PendingCard(
    pending: PendingAction,
    vm: ChatViewModel,
) {
    val context = LocalContext.current
    val runtime =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
            vm.permissionResult(res.isNotEmpty() && res.values.all { it })
        }
    val exactAlarm =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            vm.permissionResult(canScheduleExactAlarms(context))
        }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pending.prompt, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (pending) {
                    is PendingAction.Confirm -> {
                        Button(onClick = { vm.confirm(true) }) { Text("Allow") }
                        OutlinedButton(onClick = { vm.confirm(false) }) { Text("Deny") }
                    }
                    is PendingAction.Permission -> {
                        Button(onClick = {
                            if (vm.usePermissionRequester) return@Button vm.allowPermission()
                            when (val route = PermissionRoute.forPermission(context, pending.permission)) {
                                PermissionRoute.AlreadyGranted -> vm.permissionResult(true)
                                is PermissionRoute.Runtime -> runtime.launch(route.permissions.toTypedArray())
                                PermissionRoute.ExactAlarmSettings -> exactAlarm.launch(exactAlarmSettingsIntent(context))
                            }
                        }) { Text("Allow") }
                        OutlinedButton(onClick = { vm.permissionResult(false) }) { Text("Not now") }
                    }
                }
            }
        }
    }
}
