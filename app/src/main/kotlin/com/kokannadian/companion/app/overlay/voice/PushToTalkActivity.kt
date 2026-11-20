package com.kokannadian.companion.app.overlay.voice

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.kokannadian.companion.R
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.chat.GettingReady
import com.kokannadian.companion.app.chat.GettingReadyCopy
import com.kokannadian.companion.app.chat.startChatVoice
import com.kokannadian.companion.app.chat.startGuarded
import com.kokannadian.companion.app.companion.AiLabel
import com.kokannadian.companion.app.overlay.OverlayService
import com.kokannadian.companion.app.safety.SystemCardItem
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.android.voiceSettingsRepository
import com.kokannadian.companion.voice.settings.SpeechUnavailableNotice
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The app's push-to-talk screen. The overlay opens it after a long-press on Maya, with [ACTION_PUSH_TO_TALK]
 * (package-scoped, FLAG_ACTIVITY_NEW_TASK). The mic opens only while the user holds the big button **and this activity
 * is visible**: [onStop] cancels. Mic permission is asked here (a normal foreground activity), so no foreground service
 * and no microphone FGS type is needed. Not exported; singleTop, so a second long-press reuses this screen. It closes
 * itself on Cancel, and a few seconds after a reply finishes.
 *
 * Store compliance (STORE.md §6.3), reusing the chat's components: the same age + AI-notice gate as the main chat
 * ([PushToTalkGate]; not passed = onboarding, no mic), the R1 [AiLabel] next to the title, and system cards (crisis card
 * with tap-to-call / tap-to-text, AI notice) drawn by [SystemCardItem], never spoken.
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
        if (!PushToTalkGate.passed(this)) {
            openOnboarding() // R5/R6: before the gate there's no mic, no recording and no submit
            return
        }
        enableEdgeToEdge()
        lifecycleScope.launch {
            // Guarded too: a chat session that can't start (its storage unreadable, say) opens the main app, whose
            // start-up screen handles it, instead of closing the app from here.
            val chat = startGuarded { ChatSession.get(applicationContext) }
            if (chat == null) {
                openOnboarding()
                return@launch
            }
            // Guarded like chat (#395): if voice can't start (a TTS service that won't bind, unreadable voice files),
            // the app doesn't close: the user lands in the text chat instead of a blank push-to-talk screen.
            val started =
                startChatVoice(
                    create = { VoiceFactory.create(applicationContext, lifecycleScope) },
                    setUp = { v -> v to pushToTalkSession(chat, v) },
                )
            if (started == null) {
                openOnboarding()
                return@launch
            }
            voice = started.first
            session = started.second
        }
        setContent {
            CompanionTheme {
                Surface(Modifier.fillMaxSize()) {
                    session?.let { s ->
                        CloseAfterReply(s) { finish() }
                        // Already built: there's a session only after the guarded ChatSession.get in onCreate succeeded.
                        val chat = ChatSession.get(applicationContext)
                        val name by chat.companionName.collectAsState()
                        PushToTalkScreen(
                            s,
                            companionName = name,
                            model = chat.model.state,
                            onRetryLoad = { chat.retryModelLoad() },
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent) // singleTop: another long-press while open just keeps this screen
        if (!PushToTalkGate.passed(this)) openOnboarding()
    }

    /** Binds [v] like chat does and builds the screen's session. Runs inside the voice start-up guard. */
    private fun pushToTalkSession(
        chat: ChatSession,
        v: VoiceController,
    ): PushToTalkSession {
        v.bindSettings(applicationContext.voiceSettingsRepository().settings)
        v.bindVoiceHint(chat.active.map { it.profile.voiceHint }) // same companion voice style as chat
        v.bindCompanion(chat.active.map { it.profile.id }) // switching companions stops speech
        return PushToTalkSession(
            voice = v,
            chat = chat.controller.state,
            // Spoken turns aren't held while a reply streams (only typed text is: ChatViewModel).
            submit = { text, onDecision -> chat.submit(text, onDecision = onDecision) },
            hasMicPermission = { VoiceFactory.hasMicPermission(applicationContext) },
            requestMicPermission = { micPermission.launch(VoiceFactory.MIC_PERMISSION) },
            scope = lifecycleScope,
            gatePassed = { PushToTalkGate.passed(applicationContext) },
            onGateRequired = ::openOnboarding,
            // The chat card's step, so a held turn shows the same status text shows (#126 model setup).
            modelStatus =
                combine(chat.readiness, chat.model.state) { r, m -> GettingReady.of(r, m) }
                    .stateIn(lifecycleScope, SharingStarted.Eagerly, GettingReady.of(chat.readiness.value, chat.model.state.value)),
            onHeld = { text ->
                chat.heldSpoken.value = text // into the chat's input box, like a spoken message held there
                chat.modelPromptDismissed.value = false // and the card's details come back, as in chat
            },
        )
    }

    /** The main app, whose root shows the age screen, the AI notice and onboarding before any chat. */
    private fun openOnboarding() {
        session?.cancel()
        startActivity(OverlayService.openChatIntent(this))
        finish()
    }

    override fun onResume() {
        super.onResume()
        voice?.refreshSpeechOutput() // back from the phone's speech settings: voice turns on if it works now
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
        /** The overlay's action, matched by this activity's intent-filter (the manifest repeats the literal). */
        const val ACTION_PUSH_TO_TALK = OverlayHooks.ACTION_PUSH_TO_TALK

        /** How long a finished reply stays on screen before it closes itself. */
        const val CLOSE_AFTER_REPLY_MILLIS = 3_000L
    }
}

/** Closes the screen a moment after a reply finishes, unless the user presses again or should open chat. */
@Composable
private fun CloseAfterReply(
    session: PushToTalkSession,
    close: () -> Unit,
) {
    val state by session.state.collectAsState()
    val reply by session.reply.collectAsState()
    val openChat by session.openChatSuggested.collectAsState()
    val cards by session.cards.collectAsState()
    val crisis = cards.any { it.system == SystemCard.CRISIS } // a crisis card stays up until the user closes it
    // No voice: the reply was shown, not spoken, so the screen stays up for it and the "Set up voice" line.
    val noVoice = session.speechNotice.collectAsState().value != null
    LaunchedEffect(state, reply, openChat, crisis, noVoice) {
        if (state == PushToTalkState.IDLE && reply != null && !openChat && !crisis && !noVoice) {
            delay(PushToTalkActivity.CLOSE_AFTER_REPLY_MILLIS)
            close()
        }
    }
}

@Composable
internal fun PushToTalkScreen(
    session: PushToTalkSession,
    companionName: String,
    model: StateFlow<ModelState>? = null,
    onRetryLoad: () -> Unit = {},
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
    val cards by session.cards.collectAsState()
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(PushToTalkSession.title(companionName), style = MaterialTheme.typography.headlineSmall)
            AiLabel(companionName, Modifier.padding(start = 8.dp)) // R1, always visible
        }
        val status =
            when (state) {
                PushToTalkState.LISTENING -> partial.ifBlank { PushToTalkSession.LISTENING }
                PushToTalkState.THINKING -> PushToTalkSession.THINKING
                else -> reply ?: notice.orEmpty()
            }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cards.forEach { SystemCardItem(it) } // R2/R3 AI notice, R10 crisis card: system UI, never spoken
            val step by session.gettingReady.collectAsState()
            val ready = step
            if (ready != null && state == PushToTalkState.IDLE && model != null) {
                GettingReadyStatus(ready, model, companionName, onRetryLoad)
            } else {
                // TalkBack announces "Thinking…" and notices (Didn't catch that, the paywall, the permission lines) as they
                // appear. Not while listening (the partial transcript would chatter into the open mic) and not a reply,
                // which the voice already reads out when Speak replies is on.
                val announce = state == PushToTalkState.THINKING || (state != PushToTalkState.LISTENING && reply == null)
                Text(
                    status,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier.testTag(PTT_STATUS_TAG).semantics {
                            if (announce && status.isNotBlank()) liveRegion = LiveRegionMode.Polite
                        },
                )
            }
        }
        if (state == PushToTalkState.REPLYING || state == PushToTalkState.IDLE) {
            notice?.takeIf { reply != null }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        val noVoice by session.speechNotice.collectAsState()
        noVoice?.takeIf { state != PushToTalkState.LISTENING }?.let { SpeechUnavailableNotice(it) }
        // No microphone (K26): no hold button; the notice explains and Open chat (below) leads to typing.
        if (!session.noMicrophone) HoldToTalkButton(session, listening = state == PushToTalkState.LISTENING)
        if (blocked) OutlinedButton(onClick = onOpenAppInfo) { Text(PushToTalkSession.OPEN_APP_INFO) }
        if (openChat) OutlinedButton(onClick = onOpenChat) { Text(PushToTalkSession.OPEN_CHAT) }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(PushToTalkSession.CANCEL) }
    }
}

/**
 * A held turn while the model isn't ready: the chat card's own lines (GettingReadyCopy: status, download progress,
 * "resuming", "stays in the box") and, for a failed load, its Try again. A failed download's Try again is the size /
 * Wi-Fi prompt, which lives on the chat card: Open chat (shown with this) goes there. Text only, never spoken.
 */
@Composable
private fun GettingReadyStatus(
    step: GettingReady,
    model: StateFlow<ModelState>,
    companionName: String,
    onRetryLoad: () -> Unit,
) {
    val context = LocalContext.current
    val state by model.collectAsState()
    Column(
        Modifier.fillMaxWidth().testTag("ptt-getting-ready"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(context.getString(R.string.model_ready_title, companionName), style = MaterialTheme.typography.titleSmall)
        Text(
            GettingReadyCopy.status(step, state, companionName).resolve(context),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        GettingReadyCopy.progressPercent(state)?.let { pct ->
            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
        }
        GettingReadyCopy.retrying(state)?.let { Text(it.resolve(context)) }
        // Announced once when the panel switches to this status (the mic is already closed). The status line above isn't a
        // live region: while downloading it carries the percentage and would be re-read on every update. No held line on
        // the RAM and crashed can't-run steps (GettingReadyCopy.held returns null there).
        GettingReadyCopy.held(step, companionName)?.let {
            Text(
                it.resolve(context),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag(PTT_HELD_TAG).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (step.retry == GettingReady.Retry.LOAD) {
            Button(onClick = onRetryLoad, modifier = Modifier.testTag("ptt-model-retry")) {
                Text(context.getString(R.string.model_try_again))
            }
        }
    }
}

/** The hold-to-talk button's test tag (PushToTalkPanelUiTest). */
internal const val HOLD_TO_TALK_TAG = "ptt-hold"

/** The status line's test tag ("Listening…", "Thinking…", a notice or the reply). */
internal const val PTT_STATUS_TAG = "ptt-status"

/** The held-while-loading line's test tag ("Your message stays in the box until … is ready."). */
internal const val PTT_HELD_TAG = "ptt-held"

/**
 * Press = listen, release = send, drag off the button = cancel. TalkBack: a double tap starts listening ("Double-tap to
 * hold to talk") and, while listening, a second one sends ("Double-tap to stop and send").
 */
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
            .testTag(HOLD_TO_TALK_TAG)
            // One TalkBack stop that reads the button's own text ("Hold to talk" / "Listening…") with its role and tap
            // action; without merging, the label sat on a separate text node and the button itself had none.
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(label = if (listening) PushToTalkSession.STOP_AND_SEND else PushToTalkSession.HOLD_TO_TALK) {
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
