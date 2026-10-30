package com.kokannadian.companion.app.chat

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.app.BuildInfo
import com.kokannadian.companion.app.licensing.ActivityBillingHost
import com.kokannadian.companion.app.settings.SettingsScreen
import com.kokannadian.companion.app.ui.theme.BubbleSender
import com.kokannadian.companion.app.ui.theme.ChatBubble
import com.kokannadian.companion.avatar.AvatarView
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.paywall.PaywallScreen
import kotlinx.coroutines.delay
import com.kokannadian.companion.licensing.R as LicensingR

@Composable
fun ChatScreen(vm: ChatViewModel) {
    val state by vm.state.collectAsState()
    val name by vm.companionName.collectAsState()
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    val entitlement by vm.entitlement.collectAsState()
    val paywall by vm.paywall.collectAsState()
    val listState = rememberLazyListState()

    // An unanswered approval card expires after 2 minutes (the registry's TTL): counts as denied.
    val card = state.pending as? PendingAction.Confirm
    LaunchedEffect(card?.request?.id) {
        val req = card?.request ?: return@LaunchedEffect
        delay((req.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0))
        vm.expireStaleApproval()
    }

    val current = entitlement
    if (paywall.visible && current != null) {
        val context = LocalContext.current
        BackHandler { vm.closePaywall() }
        PaywallScreen(
            entitlement = current,
            price = paywall.price,
            onUnlock = { context.findActivity()?.let { vm.purchase(ActivityBillingHost(it)) } },
            onRestore = vm::restore,
            onNotNow = vm::closePaywall,
            modifier = Modifier.safeDrawingPadding(),
            busy = paywall.busy,
            message = paywall.message?.let { stringResource(it) },
        )
        return
    }

    if (showSettings) {
        SettingsScreen(
            name,
            onRename = vm::rename,
            onResetName = vm::resetName,
            entitlement = current,
            onUnlock = {
                showSettings = false
                vm.openPaywall()
            },
        ) { showSettings = false }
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
            if (vm.licensingEnforced) TrialChip(current, onClick = vm::openPaywall)
            TextButton(onClick = { showSettings = true }) { Text("Settings") }
        }
        AvatarView(state.avatar, Modifier.semantics { contentDescription = "$name avatar" })
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
            if (state.messages.isEmpty()) {
                item { ChatBubble("Hi! I'm $name. What's on your mind?", BubbleSender.COMPANION) }
            }
            items(state.messages, key = { it.id }) { m ->
                ChatBubble(m.text, if (m.fromUser) BubbleSender.USER else BubbleSender.COMPANION)
            }
        }
        state.pending?.let { PendingCard(it, vm) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Say something") })
            Button(
                onClick = {
                    val text = input.trim()
                    if (text.isEmpty()) return@Button
                    // Cleared only once sent; if the trial is over the paywall opens and the text stays.
                    vm.submit(text) { input = "" }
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
}

/** Small trial status in the chat header; tapping it opens the paywall. Nothing once unlocked. */
@Composable
private fun TrialChip(
    entitlement: Entitlement?,
    onClick: () -> Unit,
) {
    val label =
        when (entitlement) {
            is Entitlement.Trial ->
                stringResource(LicensingR.string.trial_chip, entitlement.daysRemaining, entitlement.messagesRemaining)
            is Entitlement.Expired -> stringResource(LicensingR.string.trial_chip_ended)
            Entitlement.Unlocked, null -> return
        }
    AssistChip(onClick = onClick, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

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
