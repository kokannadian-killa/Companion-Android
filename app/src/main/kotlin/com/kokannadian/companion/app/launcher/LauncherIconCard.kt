package com.kokannadian.companion.app.launcher

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import com.kokannadian.companion.R
import com.kokannadian.companion.core.companion.CompanionProfile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The alias the user answered "Keep current icon" for, so the card doesn't come back for that companion. */
class LauncherIconPrefs(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var declined: String?
        get() = prefs.getString(KEY_DECLINED, null)
        set(value) {
            prefs.edit { if (value == null) remove(KEY_DECLINED) else putString(KEY_DECLINED, value) }
        }

    internal companion object {
        const val FILE = "launcher_icon"
        const val KEY_DECLINED = "declined_alias"
    }
}

/**
 * Asks before the launcher icon follows [companion]: when its alias isn't the one the launcher shows (and the user
 * hasn't kept the current icon for it), [LauncherIconCard] says the home-screen icon will change; only "Change icon"
 * switches ([LauncherIcons.switchTo]). Gated companions map to Maya's alias, so with the roster gate this never shows.
 * PackageManager and prefs work runs on [io].
 */
@Composable
fun LauncherIconPrompt(
    companion: CompanionProfile,
    companionName: String,
    icons: LauncherIcons = rememberLauncherIcons(),
    prefs: LauncherIconPrefs = rememberLauncherIconPrefs(),
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    var asking by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(companion.id) {
        failed = false
        asking =
            withContext(io) {
                icons.target(companion).takeIf { it != prefs.declined && icons.needsSwitch(companion) }
            }
    }
    val target = asking ?: return
    LauncherIconCard(
        companionName = companionName,
        failed = failed,
        onChange = {
            scope.launch {
                if (withContext(io) { icons.switchTo(companion) }) {
                    withContext(io) { if (prefs.declined != null) prefs.declined = null }
                    asking = null
                } else {
                    failed = true // the current icon stays; the card says so
                }
            }
        },
        onKeep = {
            asking = null
            scope.launch { withContext(io) { prefs.declined = target } }
        },
        onDismiss = { asking = null }, // not now: asked again next time, nothing saved
    )
}

@Composable
private fun rememberLauncherIcons(): LauncherIcons {
    val context = LocalContext.current
    return remember { LauncherIcons(context) }
}

@Composable
private fun rememberLauncherIconPrefs(): LauncherIconPrefs {
    val context = LocalContext.current
    return remember { LauncherIconPrefs(context) }
}

/**
 * "Change the app icon?" Says the home-screen icon will change to [companionName]'s and that some launchers move or
 * drop the old shortcut (the app stays in the app list). [failed]: the switch didn't go through, the icon is unchanged.
 */
@Composable
fun LauncherIconCard(
    companionName: String,
    failed: Boolean,
    onChange: () -> Unit,
    onKeep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val app = stringResource(R.string.app_name)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(LauncherIconTags.CARD),
        title = { Text(stringResource(R.string.launcher_icon_title)) },
        text = {
            Text(
                if (failed) {
                    stringResource(R.string.launcher_icon_failed)
                } else {
                    stringResource(R.string.launcher_icon_body, companionName, app)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            if (!failed) {
                TextButton(onClick = onChange, modifier = Modifier.testTag(LauncherIconTags.CHANGE)) {
                    Text(stringResource(R.string.launcher_icon_change))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onKeep, modifier = Modifier.testTag(LauncherIconTags.KEEP)) {
                Text(stringResource(R.string.launcher_icon_keep))
            }
        },
    )
}

/** Test tags on [LauncherIconCard]. */
internal object LauncherIconTags {
    const val CARD = "launcher-icon-card"
    const val CHANGE = "launcher-icon-change"
    const val KEEP = "launcher-icon-keep"
}
