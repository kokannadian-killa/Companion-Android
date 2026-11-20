package com.kokannadian.companion.app.startup

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.CompanionTheme

/** Test tags on [StartupErrorScreen]. */
internal object StartupErrorTags {
    const val SCREEN = "startup_error_screen"
    const val DETAILS = "startup_error_details"
    const val RETRY = "startup_error_retry"
}

/**
 * Shown by MainActivity when [AppStartup.prepareGuarded] fails, instead of the process dying with Android's
 * "keeps stopping" dialog. It states the real error ([startupErrorDetails]: version, every cause with its type,
 * message and top frames) so a tester can copy it without adb. Nothing is sent anywhere and nothing goes to logcat
 * (R14); the text stays on screen and in the clipboard only if the user copies it.
 */
@Composable
fun StartupErrorScreen(
    error: Throwable,
    onRetry: () -> Unit,
) {
    val details = remember(error) { startupErrorDetails(error) }
    StartupErrorScreen(details, onRetry, lastCrash = false)
}

/**
 * The same screen for a text report: [lastCrash] = the crash [LastCrash] recorded on the previous run (the button then
 * says Continue and starts the app normally), else a startup failure in this run (Try again).
 */
@Composable
fun StartupErrorScreen(
    details: String,
    onRetry: () -> Unit,
    lastCrash: Boolean,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    CompanionTheme {
        Surface(Modifier.fillMaxSize().testTag(StartupErrorTags.SCREEN)) {
            Column(
                Modifier.safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val appName = stringResource(R.string.app_name)
                Text(
                    stringResource(if (lastCrash) R.string.last_crash_title else R.string.startup_error_title, appName),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(stringResource(if (lastCrash) R.string.last_crash_body else R.string.startup_error_body))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRetry, modifier = Modifier.testTag(StartupErrorTags.RETRY)) {
                        Text(stringResource(if (lastCrash) R.string.last_crash_continue else R.string.startup_error_retry))
                    }
                    OutlinedButton(onClick = {
                        context
                            .getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("startup error", details))
                        copied = true
                    }) { Text(stringResource(if (copied) R.string.startup_error_copied else R.string.startup_error_copy)) }
                    OutlinedButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }) { Text(stringResource(R.string.startup_error_app_info)) }
                }
                SelectionContainer {
                    Text(
                        details,
                        modifier = Modifier.testTag(StartupErrorTags.DETAILS),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

/**
 * Plain-text report of a startup failure: the app version, then each throwable in the cause chain (type, message and
 * up to [framesPerCause] stack frames). Pure, so it is unit-tested without a device.
 */
fun startupErrorDetails(
    error: Throwable,
    versionName: String = BuildConfig.VERSION_NAME,
    sdkInt: Int = android.os.Build.VERSION.SDK_INT,
    framesPerCause: Int = 12,
): String =
    buildString {
        append("Version ")
            .append(versionName)
            .append(" · Android API ")
            .append(sdkInt)
            .append('\n')
        var t: Throwable? = error
        val seen = HashSet<Throwable>()
        var first = true
        while (t != null && seen.add(t)) {
            if (!first) append("Caused by: ")
            append(t.javaClass.name)
            t.message?.let { append(": ").append(it) }
            append('\n')
            t.stackTrace.take(framesPerCause).forEach { append("    at ").append(it).append('\n') }
            if (t.stackTrace.size > framesPerCause) append("    … ").append(t.stackTrace.size - framesPerCause).append(" more\n")
            first = false
            t = t.cause
        }
    }.trimEnd()
