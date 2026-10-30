package com.kokannadian.companion.app.overlay.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.overlay.OverlayService
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.android.voiceSettingsRepository
import kotlinx.coroutines.launch

/**
 * The app's push-to-talk screen, opened by a long-press on the overlay (OverlayVoiceSession). The mic opens only
 * while the user holds the big button **and this activity is visible**: [onStop] cancels. Mic permission is asked
 * here (a normal foreground activity), so no foreground service and no microphone FGS type is needed.
 * Not exported: only the app opens it.
 */
class PushToTalkActivity : ComponentActivity() {
    private var voice: VoiceController? = null
    private var session by mutableStateOf<PushToTalkSession?>(null)

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            session?.onMicPermissionResult(granted, canAskAgain = shouldShowRequestPermissionRationale(VoiceFactory.MIC_PERMISSION))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            val chat = ChatSession.get(applicationContext)
            val v = VoiceFactory.create(applicationContext, lifecycleScope).also { voice = it }
            v.bindSettings(applicationContext.voiceSettingsRepository().settings)
            session =
                PushToTalkSession(
                    voice = v,
                    chat = chat.controller.state,
                    submit = chat::submit,
                    hasMicPermission = { VoiceFactory.hasMicPermission(applicationContext) },
                    requestMicPermission = { micPermission.launch(VoiceFactory.MIC_PERMISSION) },
                    scope = lifecycleScope,
                )
        }
        setContent {
            CompanionTheme {
                Surface(Modifier.fillMaxSize()) {
                    session?.let { s ->
                        PushToTalkScreen(
                            s,
                            onCancel = {
                                s.cancel()
                                finish()
                            },
                            onOpenChat = {
                                startActivity(OverlayService.openChatIntent(this))
                                finish()
                            },
                            onOpenAppInfo = {
                                startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        session?.cancel() // recording only while this screen is visible
        voice?.stopSpeaking()
    }

    override fun onDestroy() {
        session?.close()
        voice?.close()
        super.onDestroy()
    }

    companion object {
        /** NEW_TASK: started from the overlay service, not from an activity. */
        fun intent(context: Context): Intent = Intent(context, PushToTalkActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

@Composable
private fun PushToTalkScreen(
    session: PushToTalkSession,
    onCancel: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    val state by session.state.collectAsState()
    val notice by session.notice.collectAsState()
    val reply by session.reply.collectAsState()
    val partial by session.partialTranscript.collectAsState()
    val blocked by session.permissionBlocked.collectAsState()
    val openChat by session.openChatSuggested.collectAsState()
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(PushToTalkSession.TITLE, style = MaterialTheme.typography.headlineSmall)
        val status =
            when (state) {
                PushToTalkState.LISTENING -> partial.ifBlank { PushToTalkSession.LISTENING }
                PushToTalkState.THINKING -> PushToTalkSession.THINKING
                else -> reply ?: notice.orEmpty()
            }
        Text(status, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        if (state == PushToTalkState.REPLYING || state == PushToTalkState.IDLE) {
            notice?.takeIf { reply != null }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        HoldToTalkButton(session, listening = state == PushToTalkState.LISTENING)
        if (blocked) OutlinedButton(onClick = onOpenAppInfo) { Text(PushToTalkSession.OPEN_APP_INFO) }
        if (openChat) OutlinedButton(onClick = onOpenChat) { Text(PushToTalkSession.OPEN_CHAT) }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(PushToTalkSession.CANCEL) }
    }
}

/** Press = listen, release = send, drag off the button = cancel. TalkBack: a tap toggles listening. */
@Composable
private fun HoldToTalkButton(
    session: PushToTalkSession,
    listening: Boolean,
) {
    val color = if (listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(180.dp)
            .clip(CircleShape)
            .background(color)
            .semantics {
                role = Role.Button
                onClick(label = PushToTalkSession.HOLD_TO_TALK) {
                    if (listening) session.release() else session.press()
                    true
                }
            }.pointerInput(session) {
                awaitEachGesture {
                    awaitFirstDown()
                    session.press()
                    // null = the pointer left the button or the gesture was cancelled
                    if (waitForUpOrCancellation() != null) session.release() else session.cancel()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (listening) PushToTalkSession.LISTENING else PushToTalkSession.HOLD_TO_TALK,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp),
        )
    }
}
