package com.kokannadian.companion.app.overlay

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.app.permissions.appName
import com.kokannadian.companion.app.permissions.rememberResumeTick

/**
 * "Show Maya on your home screen" switch. Off by default. Turning it on without "Display over other apps" explains
 * what that is and opens the system page (ACTION_MANAGE_OVERLAY_PERMISSION for this package); canDrawOverlays is
 * re-checked on every resume, which finishes the turn-on or drops the switch if the permission was revoked.
 */
@Composable
fun OverlayToggleCard(
    companionName: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val controller = remember { OverlayController(context) }
    if (!controller.available) return
    val app = appName()
    val tick = rememberResumeTick()
    var on by remember { mutableStateOf(controller.isOn()) }
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(tick) {
        on = controller.onResume()
        if (on) waiting = false
    }
    val label = stringResource(R.string.overlay_toggle_label, companionName)
    // Scheme roles from the selected companion's palette (CompanionTheme), so the card re-themes on a switch.
    Card(
        modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            on -> stringResource(R.string.overlay_state_on, companionName)
                            waiting -> stringResource(R.string.overlay_state_waiting)
                            else -> stringResource(R.string.overlay_state_off)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = on,
                    modifier = Modifier.semantics { contentDescription = label },
                    onCheckedChange = { want ->
                        when (val r = controller.setEnabled(want)) {
                            OverlayController.Result.Started -> on = true
                            OverlayController.Result.Stopped -> {
                                on = false
                                waiting = false
                            }
                            is OverlayController.Result.NeedsPermission -> {
                                waiting = true
                                if (!openOverlaySettings(context, r.intent)) waiting = false
                            }
                        }
                    },
                )
            }
            Text(
                stringResource(R.string.overlay_explain, companionName, app),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.overlay_note_reboot, companionName, app),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Opens the "Display over other apps" page; false if it couldn't: no such page on this device (ActivityNotFoundException,
 * e.g. Android Go) or a page we may not start (SecurityException, device policy or work profile), so the switch stops
 * waiting instead of crashing.
 */
internal fun openOverlaySettings(
    context: Context,
    intent: Intent,
): Boolean =
    try {
        context.startActivity(intent)
        true
    } catch (_: RuntimeException) {
        false
    }
