package com.kokannadian.companion.app.permissions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kokannadian.companion.R
import com.kokannadian.companion.actions.permissions.isSatisfied
import com.kokannadian.companion.app.onboarding.COMPANION_DEFAULT_NAME
import com.kokannadian.companion.app.overlay.OverlayToggleCard
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus
import kotlinx.coroutines.launch

/** @string/app_name, for filling [PermissionCopy] text. */
@Composable
fun appName(): String = stringResource(R.string.app_name)

/** Increments every time the screen resumes (e.g. back from Settings), so statuses are re-read. */
@Composable
fun rememberResumeTick(): Int {
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return tick
}

/** Current status of [permission], re-read on every resume and after each request. */
@Composable
fun rememberPermissionStatus(
    requester: PermissionRequester,
    permission: CompanionPermission,
): Pair<PermissionStatus, suspend () -> Unit> {
    val tick = rememberResumeTick()
    var bump by remember { mutableIntStateOf(0) }
    val status = remember(permission, tick, bump) { requester.status(permission) }
    return status to {
        requester.request(permission)
        bump++
    }
}

/**
 * The body of one onboarding permission step: an action button (or a ✓ once granted) and what skipping means.
 * Never blocks: the pager's Next / Not now always works.
 */
@Composable
fun PermissionStepCard(
    requester: PermissionRequester,
    permission: CompanionPermission,
) {
    val app = appName()
    val scope = rememberCoroutineScope()
    val (status, request) = rememberPermissionStatus(requester, permission)
    var asked by remember { mutableStateOf(false) }
    val opensSettings = (requester as? PermissionRequestHints)?.willOpenSettings(permission) == true
    val isNotif = permission == CompanionPermission.NOTIFICATIONS
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (status.isSatisfied) {
                Text(
                    stringResource(if (isNotif) R.string.perm_notif_granted else R.string.perm_exact_granted),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                if (isNotif && opensSettings) {
                    val channelOnly = (requester as? PermissionRequestHints)?.remindersChannelOnlyOff() == true
                    Text(
                        stringResource(
                            if (channelOnly) R.string.perm_notif_channel_blocked_hint else R.string.perm_notif_blocked_hint,
                            app,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                    )
                }
                Button(onClick = {
                    scope.launch {
                        request()
                        asked = true
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(
                            when {
                                !isNotif -> R.string.approval_open_settings
                                opensSettings -> R.string.approval_open_settings
                                else -> R.string.perm_notif_allow
                            },
                        ),
                    )
                }
                Text(
                    stringResource(if (isNotif) R.string.perm_notif_skip_note else R.string.perm_exact_skip_note, app),
                    style = if (asked) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * A small "Permissions" settings section: notification + exact-alarm state, each with a way to turn it on.
 * Reusable in a future settings screen; today it's shown by [PermissionsActivity].
 */
@Composable
fun PermissionsSection(
    requester: PermissionRequester,
    modifier: Modifier = Modifier,
    companionName: String = COMPANION_DEFAULT_NAME,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(PermissionCopy.SECTION_TITLE, style = MaterialTheme.typography.titleLarge)
        Text(
            PermissionCopy.SECTION_BODY,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PermissionRow(requester, CompanionPermission.NOTIFICATIONS, PermissionCopy.ROW_NOTIFICATIONS)
        PermissionRow(requester, CompanionPermission.EXACT_ALARMS, PermissionCopy.ROW_EXACT)
        // Opt-in floating overlay ("Display over other apps"); hidden when BuildConfig.OVERLAY_ENABLED is false.
        OverlayToggleCard(companionName)
        // Calendar needs no permission (the calendar app's own insert screen); shown so the list is complete.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(PermissionCopy.ROW_CALENDAR, style = MaterialTheme.typography.titleMedium)
                Text(
                    PermissionCopy.CALENDAR_WHY,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    requester: PermissionRequester,
    permission: CompanionPermission,
    label: String,
) {
    val scope = rememberCoroutineScope()
    val (status, request) = rememberPermissionStatus(requester, permission)
    val opensSettings = (requester as? PermissionRequestHints)?.willOpenSettings(permission) == true
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(
                    stateText(permission, status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!status.isSatisfied) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = { scope.launch { request() } }) {
                    Text(if (opensSettings) PermissionCopy.NOTIF_OPEN_SETTINGS else PermissionCopy.BUTTON_TURN_ON)
                }
            }
        }
    }
}

internal fun stateText(
    permission: CompanionPermission,
    status: PermissionStatus,
): String =
    when (status) {
        PermissionStatus.GRANTED -> PermissionCopy.STATE_ON
        PermissionStatus.NOT_REQUIRED -> PermissionCopy.STATE_NOT_NEEDED
        PermissionStatus.UNKNOWN -> PermissionCopy.STATE_UNKNOWN
        PermissionStatus.DENIED, PermissionStatus.SETTINGS_UNAVAILABLE ->
            if (permission == CompanionPermission.NOTIFICATIONS) PermissionCopy.STATE_NOTIF_OFF else PermissionCopy.STATE_EXACT_OFF
    }
