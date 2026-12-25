package com.kokannadian.companion.app.chat

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.R
import com.kokannadian.companion.app.BuildInfo
import com.kokannadian.companion.app.companion.PlaceholderCopy
import com.kokannadian.companion.app.licensing.ActivityBillingHost
import com.kokannadian.companion.app.report.ReportFlow
import com.kokannadian.companion.app.report.ReportTarget
import com.kokannadian.companion.app.report.ReportableBubble
import com.kokannadian.companion.app.safety.SystemCardItem
import com.kokannadian.companion.app.settings.SettingsScreen
import com.kokannadian.companion.app.ui.theme.CompanionVisuals
import com.kokannadian.companion.avatar.AvatarView
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.chat.report.ReplyContext
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.paywall.PaywallScreen
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.settings.OnResume
import com.kokannadian.companion.voice.settings.SpeechUnavailableNotice
import com.kokannadian.companion.licensing.R as LicensingR

@Composable
fun ChatScreen(vm: ChatViewModel) {
    val state by vm.state.collectAsState()
    val name by vm.companionName.collectAsState()
    var input by vm.draft // in the ViewModel, so a rotation keeps the draft
    var showSettings by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<ReportTarget?>(null) }
    val entitlement by vm.entitlement.collectAsState()
    val paywall by vm.paywall.collectAsState()
    val heldInput by vm.heldInput.collectAsState()
    LaunchedEffect(heldInput) { if (heldInput != null && input.isBlank()) input = vm.takeHeldInput().orEmpty() }
    val listState = rememberLazyListState()
    val chatVoice by vm.voice.collectAsState()

    // An unanswered approval card expires after 2 minutes. The ToolRegistry owns that timer; this screen just renders
    // the state (the card disappears and Maya's "didn't hear back" line appears). No per-screen timer.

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
            vm.reports,
            onRename = vm::rename,
            onResetName = vm::resetName,
            entitlement = current,
            companion = vm.companionSettings,
            defaultName =
                vm.active
                    .collectAsState()
                    .value.profile.defaultName,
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
        state.typing,
    ) {
        // The typing bubble is the list's last item while it shows.
        val last = state.messages.lastIndex + if (state.typing) 1 else 0
        if (last >= 0) listState.animateScrollToItem(last)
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
        // R1: the AI label sits under the name; the name ellipsizes before the label is ever cut off.
        ChatHeader(name) {
            if (vm.licensingEnforced) TrialChip(current, onClick = vm::openPaywall)
            TextButton(onClick = { showSettings = true }) { Text(stringResource(R.string.chat_settings)) }
        }
        // LISTENING while the mic is open, TALKING while she reads a reply aloud, otherwise the chat's pose.
        val avatar =
            chatVoice
                ?.bridge
                ?.avatar
                ?.collectAsState()
                ?.value ?: state.avatar
        // TalkBack names the art actually drawn (AvatarSets lookup): Maya's set stands in until a companion's own ships.
        val profile =
            vm.active
                .collectAsState()
                .value.profile
        val avatarLabel = localizedAvatarDescription(name, profile)
        // The header art is the selected companion's set (CompanionRoster.avatarSetFor, Maya's while gated); keyed on
        // it so a live switch to a companion with another set redraws from scratch.
        key(CompanionVisuals.avatarSet(profile)) {
            AvatarView(avatar, Modifier.semantics { contentDescription = avatarLabel })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
            if (state.messages.isEmpty()) {
                // The opening line is Maya talking too, so it's reportable like any reply.
                // No "what's on your mind?" in a test build without the model (docs/IN-APP-COPY-AUDIT.md).
                val hello = UiMessage(GREETING_ID, fromUser = false, text = PlaceholderCopy.greeting(name, ChatBuild.backendKind))
                item {
                    ReportableBubble(hello, onReport = {
                        reporting = ReportTarget(null, hello.text, ReplyContext(null, "Allow", ReplyContext.MODEL_PERSONA))
                    }, onShowHidden = {})
                }
            }
            items(state.messages, key = { it.id }) { m ->
                if (m.system != null) {
                    SystemCardItem(m) // R2/R3 AI banner, R10 crisis card: system UI, not her bubble
                } else if (m.note) {
                    NoteDivider(m.text)
                } else {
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
            // The model is generating and the filters are checking the whole reply; nothing of it is shown yet.
            if (state.typing) item(key = TypingDots.TEST_TAG) { TypingBubble(name) }
        }
        state.pending?.let { PendingCard(it, vm) }
        val modelState by vm.model.collectAsState()
        val modelDismissed by vm.modelPromptDismissed.collectAsState()
        val readiness by vm.readiness.collectAsState()
        // Native build, model not loaded: the "getting ready" card names her and gives the status; a non-crisis Send is
        // held (the text stays in the box, see ChatSubmitPolicy), so Echo never answers.
        ModelSetupCard(
            readiness,
            modelState,
            modelDismissed,
            name,
            vm::modelPrompt,
            vm::downloadModel,
            vm::retryModelLoad,
            vm::dismissModelPrompt,
            vm::showModelPrompt,
            vm::cancelModelDownload,
        )
        chatVoice?.let { MicNotice(it) }
        chatVoice?.let { SpeechNotice(it) }
        // Shown only while a reply is read aloud; same stop as Send and Mic (ChatVoiceBridge.stopSpeaking).
        chatVoice?.let { StopReading(it) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(stringResource(R.string.chat_input_hint)) })
            // No microphone on this device (K26): no Mic button and no permission prompt; typing is the whole chat.
            chatVoice?.takeIf { showsMicButton(it.controller) }?.let { MicButton(it, Modifier.padding(start = 8.dp)) }
            Button(
                onClick = {
                    val text = input.trim()
                    if (text.isEmpty()) return@Button
                    // Cleared only once sent; if the trial is over (paywall) or the model isn't ready (card) the text stays.
                    // Held during a reply, it sends when the companion is done; if the box was edited meanwhile, the edit stays.
                    vm.submit(text) { if (input.trim() == text) input = "" }
                },
                // Enabled during a reply too, so a crisis message can interrupt it; other text is held (ChatSession.submit).
                modifier = Modifier.padding(start = 8.dp),
            ) { Text(stringResource(R.string.chat_send)) }
        }
        // A reply is in progress: other text is held and sends when the companion is done, so say so (Send stays enabled for a crisis).
        if (ChatInputHint.showHeld(state.busy, input)) {
            Text(
                stringResource(R.string.chat_held_while_replying, name),
                Modifier.testTag(ChatInputHint.TEST_TAG),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

/** A companion switch ("You're now chatting with Juno…"): a centred line, not a bubble, not reportable or spoken. */
@Composable
private fun NoteDivider(text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("chat-note"), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            text,
            Modifier.padding(horizontal = 8.dp).weight(3f, fill = false),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        HorizontalDivider(Modifier.weight(1f))
    }
}

/** Id of the empty-chat greeting bubble (not a controller message). */
private const val GREETING_ID = -1L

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

/** Allow / Not now approval card for state-changing tools (Not now = deny); same labels for Android permission prompts. */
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
    val notifSettings =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            vm.permissionResult(notificationsOn(context), backFromSettings = true)
        }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pending.displayPrompt, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (pending) {
                    // The buttons sit in a FlowRow ([PendingCardButtons]) inside this Row, so Not now can wrap at 320 dp.
                    is PendingAction.Confirm ->
                        PendingCardButtons(
                            stringResource(R.string.approval_allow),
                            onPrimary = { vm.confirm(true) },
                            onNotNow = { vm.confirm(false) },
                        )
                    is PendingAction.Permission -> {
                        val opensSettings = CompanionPermission.isNotificationSettings(pending.permission)
                        PendingCardButtons(
                            stringResource(if (opensSettings) R.string.approval_open_settings else R.string.approval_allow),
                            onPrimary = {
                                if (vm.usePermissionRequester) {
                                    vm.allowPermission()
                                } else {
                                    when (val route = PermissionRoute.forPermission(context, pending.permission)) {
                                        PermissionRoute.AlreadyGranted -> vm.permissionResult(true)
                                        is PermissionRoute.Runtime -> runtime.launch(route.permissions.toTypedArray())
                                        PermissionRoute.ExactAlarmSettings ->
                                            // No exact-alarm screen opens: DENIED like the real requester (set inexact),
                                            // never settings_unavailable.
                                            openExactAlarmSettings(
                                                exactAlarmSettingsIntents(context),
                                                { exactAlarm.launch(it) },
                                                { vm.permissionResult(false) },
                                            )
                                        PermissionRoute.NotificationSettings, PermissionRoute.ChannelNotificationSettings ->
                                            // No settings screen on this device at all: settings_unavailable, no retry waiting.
                                            openNotificationSettings(
                                                notificationSettingsIntents(context, route),
                                                { notifSettings.launch(it) },
                                                { vm.settingsUnavailable() },
                                            )
                                    }
                                }
                            },
                            onNotNow = { vm.permissionResult(false) },
                        )
                    }
                }
            }
        }
    }
}

/** Test tags of the approval / permission card's buttons ([PendingCardButtons]). */
internal object PendingCardTags {
    const val BUTTONS = "pending_card_buttons"
    const val PRIMARY = "pending_card_primary"
    const val NOT_NOW = "pending_card_not_now"
}

/**
 * The card's primary button (Allow / Open settings) and Not now. FlowRow (as the lists card, #372): at 320 dp the
 * card's row is 264 dp wide and French "Ouvrir les paramètres" + "Pas maintenant" don't fit side by side, so Not now
 * wraps under the primary button instead of being squeezed into a multi-line label.
 */
@Composable
internal fun PendingCardButtons(
    primaryLabel: String,
    onPrimary: () -> Unit,
    onNotNow: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.testTag(PendingCardTags.BUTTONS),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = onPrimary, modifier = Modifier.testTag(PendingCardTags.PRIMARY)) { Text(primaryLabel) }
        OutlinedButton(onClick = onNotNow, modifier = Modifier.testTag(PendingCardTags.NOT_NOW)) {
            Text(stringResource(R.string.approval_not_now))
        }
    }
}

/** Tap to talk, tap again to finish; the transcript is sent as a chat message (see [ChatVoiceBridge]). */
@Composable
private fun MicButton(
    voice: ChatVoice,
    modifier: Modifier = Modifier,
) {
    val controller = voice.controller
    val mic by controller.micState.collectAsState()
    val activity = LocalContext.current.findActivity()
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            // Granting starts listening right away. Refusing shows Maya's line; after "Don't ask again" Android
            // answers at once with no prompt, so the line points to App info instead of a Mic tap that looks dead.
            val canAskAgain = activity?.shouldShowRequestPermissionRationale(VoiceFactory.MIC_PERMISSION) ?: true
            controller.onMicPermissionResult(granted, canAskAgain)
        }
    val label = localizedMicButtonLabel(mic)
    OutlinedButton(
        onClick = {
            if (mic == MicState.NEEDS_PERMISSION) {
                permission.launch(VoiceFactory.MIC_PERMISSION)
            } else {
                controller.toggleMic() // UNAVAILABLE: re-checks, then Maya explains on micNotices
            }
        },
        modifier = modifier.semantics { contentDescription = label },
    ) { Text(if (mic == MicState.LISTENING) "Done" else "Mic") }
}

/**
 * "Voice isn't available on this phone yet. Replies will show as text." after a reply that couldn't be read aloud,
 * with **Set up voice** (confirm first). Re-checks the engine whenever the screen resumes, so the line clears once
 * voice works.
 */
@Composable
private fun SpeechNotice(voice: ChatVoice) {
    OnResume { voice.controller.refreshSpeechOutput() }
    val reason by voice.bridge.speechNotice.collectAsState()
    reason?.let { SpeechUnavailableNotice(it, onDismiss = voice.bridge::dismissSpeechNotice) }
}

/** Maya's "typing works" line when the mic can't listen, plus the live transcript while listening. */
@Composable
private fun MicNotice(voice: ChatVoice) {
    val mic by voice.controller.micState.collectAsState()
    val notice by voice.bridge.notice.collectAsState()
    val partial by voice.controller.partialTranscript.collectAsState()
    val text =
        when {
            mic == MicState.LISTENING -> if (partial.isBlank()) stringResource(R.string.chat_listening) else partial
            else -> notice
        } ?: return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (mic != MicState.LISTENING) TextButton(onClick = voice.bridge::dismissNotice) { Text(stringResource(R.string.chat_notice_ok)) }
    }
}

/**
 * [micButtonLabel] in the phone's language: English keeps [micButtonLabel]'s own words, French reads
 * values-fr/strings_first_run.xml. The visible "Mic" / "Done" stay in code (VoiceSettingsCopyTest pins them).
 */
@Composable
private fun localizedMicButtonLabel(mic: MicState): String {
    if (!isFrenchUi()) return micButtonLabel(mic)
    return stringResource(
        when (mic) {
            MicState.IDLE -> R.string.chat_mic_label_talk
            MicState.LISTENING -> R.string.chat_mic_label_listening
            MicState.NEEDS_PERMISSION -> R.string.chat_mic_label_needs_permission
            MicState.UNAVAILABLE -> R.string.chat_mic_label_unavailable
        },
    )
}

/** [avatarDescription] in the phone's language (English unchanged; French from values-fr/strings_first_run.xml). */
@Composable
private fun localizedAvatarDescription(
    name: String,
    profile: CompanionProfile,
): String {
    val english = avatarDescription(name, profile)
    if (!isFrenchUi()) return english
    val shown = CompanionRoster.avatarSetFor(profile, AvatarSets.BUNDLED)
    if (shown == profile.avatarSetId) return stringResource(R.string.chat_avatar_description, name)
    val owner = CompanionRoster.all.firstOrNull { it.avatarSetId == shown }?.defaultName ?: "a stand-in"
    return stringResource(R.string.chat_avatar_description_stand_in, name, owner)
}

@Composable
private fun isFrenchUi(): Boolean = LocalConfiguration.current.locales[0].language == "fr"
