package com.kokannadian.companion.app.overlay.voice

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.voice.android.VoiceFactory

/**
 * UNUSED since the "overlay never opens the mic" design change: PushToTalkActivity asks for the mic itself. Not
 * declared in the manifest. Candidate to delete, waiting for Ko's yes.
 *
 * Where the overlay sends the user when push-to-talk needs the microphone: a service can't show the RECORD_AUDIO
 * prompt. Explains why, asks, and finishes. Granting never starts listening; the user long-presses Maya again.
 * Not exported: only the app opens it (OverlayVoiceInstaller, from the overlay).
 */
class MicPermissionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompanionTheme {
                Surface(Modifier.fillMaxSize()) {
                    MicPermissionScreen(
                        initiallyGranted = granted(),
                        shouldExplainAgain = { shouldShowRequestPermissionRationale(VoiceFactory.MIC_PERMISSION) },
                        openAppSettings = ::openAppSettings,
                        onDone = ::finish,
                    )
                }
            }
        }
    }

    private fun granted() = ContextCompat.checkSelfPermission(this, VoiceFactory.MIC_PERMISSION) == PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    companion object {
        /** NEW_TASK: started from the overlay service, not from an activity. */
        fun intent(context: Context): Intent = Intent(context, MicPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        const val TITLE = "Let Maya hear you"
        const val BODY =
            "To talk to Maya from your home screen, hold her and speak. She needs the microphone for that. " +
                "It's only on while you hold her, and speech is turned into text on your phone unless you allowed " +
                "online recognition in Voice settings."
        const val GRANTED = "Thanks! Hold Maya on your home screen to talk to her."
        const val BLOCKED = "The microphone is turned off for this app. You can turn it on in App info › Permissions."
    }
}

private enum class MicAsk { ASK, GRANTED, DENIED, BLOCKED }

@Composable
private fun MicPermissionScreen(
    initiallyGranted: Boolean,
    shouldExplainAgain: () -> Boolean,
    openAppSettings: () -> Unit,
    onDone: () -> Unit,
) {
    var ask by remember { mutableStateOf(if (initiallyGranted) MicAsk.GRANTED else MicAsk.ASK) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            ask =
                when {
                    granted -> MicAsk.GRANTED
                    shouldExplainAgain() -> MicAsk.DENIED
                    else -> MicAsk.BLOCKED // "Don't ask again": only App info can turn it on now
                }
        }
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(MicPermissionActivity.TITLE, style = MaterialTheme.typography.headlineSmall)
        Text(
            when (ask) {
                MicAsk.GRANTED -> MicPermissionActivity.GRANTED
                MicAsk.BLOCKED -> MicPermissionActivity.BLOCKED
                else -> MicPermissionActivity.BODY
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        when (ask) {
            MicAsk.ASK, MicAsk.DENIED ->
                Button(onClick = { launcher.launch(VoiceFactory.MIC_PERMISSION) }, Modifier.fillMaxWidth()) {
                    Text("Allow microphone")
                }
            MicAsk.BLOCKED -> Button(onClick = openAppSettings, Modifier.fillMaxWidth()) { Text("Open App info") }
            MicAsk.GRANTED -> Unit
        }
        TextButton(onClick = onDone, Modifier.fillMaxWidth()) { Text(if (ask == MicAsk.GRANTED) "Done" else "Not now") }
    }
}
