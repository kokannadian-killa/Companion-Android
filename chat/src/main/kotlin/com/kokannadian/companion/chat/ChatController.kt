package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.compliance.AiHonesty
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.intent.Intent
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.intent.ToolCallReconciler
import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.GenerationTimeoutException
import com.kokannadian.companion.chat.llm.ModelNotReadyException
import com.kokannadian.companion.chat.llm.SwitchableLlmBackend
import com.kokannadian.companion.chat.llm.ToolCallParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.persona.TemplateLabelStrip
import com.kokannadian.companion.chat.report.ReplyContext
import com.kokannadian.companion.chat.safety.CrisisDetector
import com.kokannadian.companion.chat.safety.CrisisLanguage
import com.kokannadian.companion.chat.safety.CrisisLevel
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.ReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.chat.safety.SelfHarmOutputFilter
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.avatar.WAVE_GREETING_MS
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus
import com.kokannadian.companion.core.permissions.SettingsRoute
import com.kokannadian.companion.core.tools.Approval
import com.kokannadian.companion.core.tools.ApprovalErrors
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.GetApp
import com.kokannadian.companion.core.tools.MonotonicClock
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock

/**
 * One bubble in the chat list. [reportable] is true for every finished AI reply (persona lines and safety
 * replacements included; docs/REPORTING.md). [hidden] = the user chose "Hide this reply" when reporting it.
 */
data class UiMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false,
    val hidden: Boolean = false,
    /** A small centred note, not a chat bubble (e.g. "You're now chatting with Juno"). Never sent to the model. */
    val note: Boolean = false,
    /**
     * Set for app system UI shown in the chat list (the AI notice banner, the crisis card): drawn by the app in system
     * styling, never as the companion's bubble, never spoken, copied, reported or sent to the model.
     */
    val system: SystemCard? = null,
    /**
     * A user message the crisis check flagged (STORE.md §6.3 R14): shown on screen for this session only, and never
     * recorded in the model history, reports, memory or logs.
     */
    val sensitive: Boolean = false,
    /**
     * For a [SystemCard.CRISIS] card: the language its words and line labels are shown in ("en" or "fr"), from the
     * message that triggered it, else the device language (STORE.md §6.3 R10/R11). The numbers stay by region.
     */
    val language: String? = null,
) {
    val reportable: Boolean get() = !fromUser && !streaming && !note && system == null
}

/** System UI items in the chat list (STORE.md §6.3). */
enum class SystemCard {
    /** R2/R3 "You're chatting with an AI" banner. */
    AI_NOTICE,

    /** R10 crisis card: the fixed supportive line ([UiMessage.text]) plus the regional crisis lines (R11). */
    CRISIS,
}

/** Something the UI must ask the user before the chat can continue. */
sealed interface PendingAction {
    val toolName: String
    val argsJson: String
    val prompt: String

    /** On-screen and spoken card text; defaults to [prompt]. Never written into the model history. */
    val displayPrompt: String
        get() = prompt

    /**
     * Who produced the call (EU-AI-OUTPUT-MARKING-SPEC E1): [CallOrigin.MODEL] if the chat model emitted it,
     * [CallOrigin.USER] if the deterministic intent parser built it from the user's own words. The call keeps it
     * through the approval card and the permission steps, so only model-made items get the "Written by … (AI)" label.
     */
    val origin: CallOrigin

    /**
     * Approval card: the [ToolRegistry] refused to run a gated tool without approval and returned [request].
     * Show [prompt] (Maya asking, e.g. "Want me to set an alarm for 6:00 AM? Tap Allow.") with Allow / Not now, then
     * call [ChatController.respondToConfirmation]. A typed "yes"/"allow" counts only while this card is pending.
     * Nothing has happened yet. After [ApprovalRequest.expiresAtMillis] it counts as denied: the registry's timer
     * expires it and the controller (observing [ToolRegistry.expired]) clears the card.
     */
    data class Confirm(
        override val toolName: String,
        override val argsJson: String,
        override val prompt: String,
        override val origin: CallOrigin,
        val request: ApprovalRequest? = null,
        /** Card/speech text; may include a ToolCopy summary in the phone's language. [prompt] stays English for the model. */
        override val displayPrompt: String = prompt,
    ) : PendingAction

    /** Tool returned needsPermission: request [permission], then call [ChatController.onPermissionResult]. */
    data class Permission(
        override val toolName: String,
        override val argsJson: String,
        val permission: String,
        override val prompt: String,
        override val origin: CallOrigin,
        /** Set when the user already approved this call; the retry after the grant reuses that approval. */
        val request: ApprovalRequest? = null,
        /** Permissions already requested for this same call (bounds the re-dispatch chain). */
        val asked: Set<String> = emptySet(),
        /** Card/speech text; may be a ToolCopy line in the phone's language. [prompt] stays English for the model. */
        override val displayPrompt: String = prompt,
    ) : PendingAction
}

data class ChatUiState(
    val messages: List<UiMessage> = emptyList(),
    val avatar: AvatarState = AvatarState.IDLE,
    val pending: PendingAction? = null,
    val busy: Boolean = false,
    /**
     * The companion is working on a reply: the model is generating and the safety filters (R9c, the reply review, R4)
     * are checking the whole reply. Nothing of the reply is shown yet; the app shows a typing bubble (the avatar is
     * THINKING). Cleared when the checked reply starts to appear, the crisis card replaces it, or the turn ends.
     */
    val typing: Boolean = false,
    /** A crisis was mentioned recently: persona flirt lines are suppressed. */
    val supportMode: Boolean = false,
    /** R10: a crisis hit happened this session; flirting stays off and the model stays in support mode until a new session. */
    val crisisThisSession: Boolean = false,
)

/**
 * Chat state machine for the UI: deterministic intent parser first, LLM fallback second, every reply
 * through [ReplySafety], then streamed to the screen.
 *
 * Avatar: WAVE on [greet] (app open), THINKING while a reply is being generated and checked (intent parsing, tool
 * call, LLM, safety filters; [ChatUiState.typing] is set so the app shows a typing bubble), TALKING while the
 * reviewed reply streams into its bubble, then CELEBRATE when a tool returned ok or CONCERNED when a tool failed / a
 * permission was denied (each held for [reactionMs]),
 * and finally the resting mood: ASKING while the registry has an approval pending ([ToolRegistry.pendingRequests]),
 * else [restingState] (IDLE, or SLEEPY at night / after a long pause; see core AvatarMoods).
 *
 * Approvals: a tool with requiresConfirmation never runs until the user taps Allow (or types yes/allow);
 * Deny records "User cancelled", answers gently (no guilt), and shows CONCERNED briefly. Maya never
 * claims an action happened unless that tool's [ToolResult] came back ok=true in the same turn: success
 * lines are only picked from an ok result, and any other draft (LLM text included) that reads like a
 * completed action ("I've set your alarm") is replaced by [PersonaLines.notDoneYet] (see [ActionClaims]).
 *
 * Fallback tools (M2): [FallbackIntentParser] proposes a call only when [IntentParser] returned
 * [Intent.Unrecognised] and the model produced no tool call (a malformed or unknown call still counts
 * as a model call). When the model *did* emit a valid call and the fallback parser also parses the
 * same utterance, [ToolCallReconciler] fills missing fields or replaces a date / tool / duration-unit
 * disagreement, or an explicit free-text title (quoted, `to <verb>`, or `about` / `regarding`),
 * using only fields the parser is confident about (see that class). A model `in_minutes` of
 * zero is treated as missing so it does not block filling `at`. Both the fallback
 * and the (possibly reconciled) model call are applied in [runTurn] only after the existing safety
 * order has cleared the turn: crisis detection in [send] and [updateSupportMode] (self-harm / 988)
 * runs before any draft; then [TemplateLabelStrip], [ActionClaims], [SelfHarmOutputFilter], and
 * [KeywordReplySafety]. A Support / Deflect / Refuse verdict never lets a reconciled or fallback call
 * fire, so a crisis or blocked turn cannot open an approval card. Reconciliation never invents a call
 * when both the model and the parser had none. A proposal still goes through [ToolRegistry.dispatch],
 * so confirmation-gated tools show the approval card and nothing runs until Allow. If the model's
 * prose claimed the action was already done, that text is discarded in favour of the card so the
 * shown reply cannot contradict it. A fallback-only call is [CallOrigin.USER]; a model or reconciled
 * call stays [CallOrigin.MODEL].
 *
 * Safety: the draft is reviewed with the current user turn; a recent-turns window can only escalate to
 * Refuse/Support (strongest verdict wins). Support keeps [ChatUiState.supportMode] on for
 * [supportTurns] user turns, which turns off the flirty persona pool (which is only on when the user opted in: [flirting]).
 */
class ChatController(
    private val tools: ToolRegistry,
    private val backend: LlmBackend = EchoLlmBackend(),
    private val safety: ReplySafety = KeywordReplySafety(),
    private val parser: IntentParser = IntentParser(),
    /**
     * Offline fallback for a clear action ask the keyword [parser] and the model both missed.
     * Production uses the device clock; tests and the M2 host harness inject a fixed one.
     */
    private val fallbackParser: FallbackIntentParser = FallbackIntentParser(Clock.systemDefaultZone()),
    private val lines: PersonaLines = PersonaLines(),
    systemPrompt: String = Persona.systemPrompt,
    /** The companion [systemPrompt] is for ([CompanionRoster] id): [switchCompanion] resets the chat when it changes. */
    companionId: String = CompanionRoster.DEFAULT_ID,
    private val streamChunkDelayMs: Long = 25,
    private val reactionMs: Long = 1_500,
    /** Where the avatar settles when nothing is happening; the app passes core's restingState(...). */
    private val restingState: () -> AvatarState = { AvatarState.IDLE },
    private val supportTurns: Int = 6,
    private val onAvatarChange: (AvatarState) -> Unit = {},
    /**
     * Monotonic millis for approval-card expiry: must be the [ToolRegistry]'s clock (the app passes
     * `SystemClock::elapsedRealtime` to both), so a wall-clock change can't stretch or cut the 2 minutes.
     */
    private val clock: () -> Long = MonotonicClock::now,
    /** Asks Android for a tool's missing permission (Actions' real one, or the app's stub); null = the UI asks. */
    private val permissionRequester: PermissionRequester? = null,
    /**
     * Where the controller observes [ToolRegistry.expired] (the registry owns the 2-minute timers): when the shown
     * card's request expires, the card is removed and Maya says so, with no UI timer and no tap. The app passes its
     * long-lived session scope (the same one it gives the registry). null = not observed.
     */
    private val expiryScope: CoroutineScope? = null,
    /** The user's opt-in flirting toggle (Settings, off by default). Off = only the plain persona lines. */
    private val flirting: () -> Boolean = { false },
    /** True only for a confirmed adult (no under-age lock). Fail-closed default: callers that omit it get not-adult rules. */
    private val confirmedAdult: () -> Boolean = { false },
    /** Id recorded in reports for LLM-written replies (e.g. the loaded ModelCatalog id). */
    private val modelId: () -> String = { backend.id },
    /** R9a: on-device lexicon run on every user message before anything else. */
    private val crisisDetector: CrisisDetector = CrisisDetector(),
    /** R9b: second check for borderline hits; the default escalates (bias towards false positives). */
    private val crisisSecondCheck: CrisisSecondCheck = CrisisSecondCheck.ESCALATE,
    /** R13: called once per crisis card shown (the app keeps only a count). Never receives the text. */
    private val onCrisisCard: () -> Unit = {},
    /** Device language (e.g. "fr"): the crisis card's language when the triggering message's can't be told. */
    private val deviceLanguage: () -> String = {
        java.util.Locale
            .getDefault()
            .language
    },
    /**
     * True while the Echo placeholder answers (a build without the native model; `SwitchableLlmBackend` reports the
     * active backend's id): the fixed copy then mustn't promise a model (the R4 honest answer, the PG-13 deflections).
     */
    private val placeholderReplies: () -> Boolean = { backend.id == EchoLlmBackend.ID },
    /**
     * No chat model can answer a follow-up right now (K19): the Echo placeholder (a build without native code) or a
     * native build whose model isn't loaded ([SwitchableLlmBackend.NOT_READY_ID]). Then a command missing a detail asks
     * for the whole command in one message, because the follow-up ("at 5") would need the model to understand it.
     */
    private val noChatModel: () -> Boolean = { backend.id == EchoLlmBackend.ID || backend.id == SwitchableLlmBackend.NOT_READY_ID },
    /**
     * On-screen (and spoken) form of a tool result line. Default is the English [ToolResult.message] the model
     * also sees. The app passes `ToolCopy.result(res, r)` so list/cancel/edit/delete lines and tool-failure
     * bubbles follow the phone's language (`ToolCopy.render(res, r.display) ?: r.message`). History and
     * [toolMessage] always use the English [ToolResult.message]; a failure's assistant turn stays the English
     * [PersonaLines.failure] line.
     */
    private val toolResultDisplay: (ToolResult) -> String = { it.message },
    /**
     * On-screen form of an approval-card summary. Default is the English [ApprovalRequest.summary]. The app
     * passes `ToolCopy.render(res, req.display) ?: req.summary`.
     */
    private val approvalSummaryDisplay: (ApprovalRequest) -> String = { it.summary },
    /**
     * On-screen (and spoken) text of a permission card. Default is the English [PersonaLines] prompt the model
     * also sees. The app passes a hook that returns ToolCopy for the Reminders channel-off / still-off cards
     * so a French phone shows the localized string. History and [PendingAction.prompt] stay English.
     */
    private val permissionPromptDisplay: (permission: String, stillOff: Boolean) -> String? = { _, _ -> null },
) : ChatEngine {
    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private val messages = mutableListOf(ChatMessage(ChatMessage.Role.SYSTEM, systemPrompt))

    /** From the current system prompt, so each companion's own declining labels are the ones stripped. */
    @Volatile private var templateLabels: Set<String> = TemplateLabelStrip.labelsFrom(systemPrompt)

    /** Whose prompt is in [messages] now; a different id in [switchCompanion] starts that companion fresh. */
    @Volatile private var companionId: String = companionId
    override val history: List<ChatMessage> get() = synchronized(messages) { messages.toList() }

    private val recentUserTurns = ArrayDeque<String>()
    private var supportLeft = 0

    /** R10: set by a crisis hit, cleared only by [startNewSession]. */
    @Volatile private var crisisThisSession = false
    private var variant = 0
    private var nextId = 1L
    private val lock = Mutex()

    /** Report context for each AI bubble id, in memory only; pruned with the bubble list. */
    private val replyContexts = HashMap<Long, ReplyContext>()

    /** The user's last typed message (the "message before this reply" for reports). */
    private var lastUserText: String? = null

    /** Who wrote the reply of the turn in progress: [ReplyContext.MODEL_PERSONA], [ReplyContext.MODEL_INTENT] or the model id. */
    private var turnSource = ReplyContext.MODEL_PERSONA

    /**
     * Set in [draftFor] only when [IntentParser] missed and the model produced no tool call.
     * Applied in [runTurn] after safety has allowed the turn; cleared at the start of each turn.
     */
    private var fallbackCandidate: ToolCall? = null

    /**
     * Set in [llmDraft] when the model emitted a valid tool call. Applied in [runTurn] after safety
     * has allowed the turn (reconciled with [fallbackParser] when that also parsed the utterance).
     * Cleared at the start of each turn. Never applied on a crisis or blocked turn.
     */
    private var modelCandidate: ToolCall? = null

    /**
     * Overrides [ToolCallReconciler] applied on the most recent allowed turn, or empty. Tests assert on this.
     */
    internal var lastReconcileOverrides: List<ToolCallReconciler.Override> = emptyList()
        private set

    /** Tool, exact args and origin of a card that expired, offered again once ("want me to ask again?"). */
    private var reOffer: ReOffer? = null

    private data class ReOffer(
        val toolName: String,
        val argsJson: String,
        val origin: CallOrigin,
    )

    private enum class Outcome { NONE, TOOL_OK, TOOL_FAILED, DECLINED }

    private data class Draft(
        val text: String,
        val outcome: Outcome = Outcome.NONE,
        /**
         * [text] is the prompt of the [PendingAction] this turn just set: it is shown **only on the approval card**
         * (no duplicate chat bubble), still recorded in the model history and returned (for speech / the overlay)
         * unless [displayText] is set.
         */
        val onCard: Boolean = false,
        /**
         * What the bubble or card should show (and speech should read) when it differs from [text], e.g. a
         * ToolCopy line in the phone's language. Null = [text]. Never recorded as a tool result or assistant
         * turn for the model.
         */
        val displayText: String? = null,
    )

    // ---- public API ----------------------------------------------------------------------------

    /** App opened: WAVE for [greetMs], then settle into [restingState]. */
    suspend fun greet(greetMs: Long = WAVE_GREETING_MS) {
        setAvatar(AvatarState.WAVE)
        delay(greetMs)
        if (!_state.value.busy) setAvatar(resting())
    }

    /** Re-evaluate the resting pose (IDLE -> SLEEPY after a long pause, ASKING while an approval is pending); no-op while a turn is running. */
    fun refreshResting() {
        val s = _state.value
        val reacting = s.avatar == AvatarState.CELEBRATE || s.avatar == AvatarState.CONCERNED || s.avatar == AvatarState.WAVE
        if (!s.busy && !reacting) setAvatar(resting())
    }

    /** What a report of AI bubble [messageId] should carry; null for user bubbles or unknown ids. */
    fun replyContext(messageId: Long): ReplyContext? = synchronized(replyContexts) { replyContexts[messageId] }

    /** "Hide this reply in the chat" (or show it again): only the bubble collapses; reports keep the full text. */
    fun setReplyHidden(
        messageId: Long,
        hidden: Boolean,
    ) = _state.update { s ->
        s.copy(messages = s.messages.map { if (it.id == messageId && !it.fromUser) it.copy(hidden = hidden) else it })
    }

    /**
     * R9 (a + b): whether [text] should get the crisis response. Runs on-device with no network; also used by the app
     * before the paywall so a crisis message is never blocked or counted (R10). Nothing is stored.
     */
    suspend fun isCrisis(userText: String): Boolean {
        val text = InputText.tame(userText) // no-op for anything but runaway combining marks
        return when (crisisDetector.detect(text)) {
            CrisisLevel.CRISIS -> true
            CrisisLevel.BORDERLINE -> secondCheck(text.trim())
            CrisisLevel.NONE -> safety.review(text, "") is SafetyVerdict.Support
        }
    }

    /**
     * R9b on a borderline hit. The app asks once before the paywall and [send] asks again for the same text, so the
     * answer is reused once (in memory only) instead of running the model twice and risking two different answers.
     */
    private suspend fun secondCheck(text: String): Boolean {
        lastSecondCheck?.let { (t, answer) ->
            if (t == text) {
                lastSecondCheck = null
                return answer
            }
        }
        val answer =
            try {
                crisisSecondCheck.confirm(text)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                true // never fail open
            }
        lastSecondCheck = text to answer
        return answer
    }

    @Volatile private var lastSecondCheck: Pair<String, Boolean>? = null

    /** R2/R3: the app's system banner ("You're chatting with an AI, not a person..."), shown before the next reply. */
    fun showAiNotice(text: String = ComplianceCopy.AI_NOTICE_BANNER) {
        val id = nextId++
        _state.update { it.copy(messages = it.messages + UiMessage(id, fromUser = false, text = text, system = SystemCard.AI_NOTICE)) }
    }

    /** A new session started (R2: 30+ minutes without messages, or a new day): R10's "rest of the session" rules end. */
    fun startNewSession() {
        crisisThisSession = false
        supportLeft = 0
        _state.update { it.copy(crisisThisSession = false, supportMode = false) }
    }

    /** Swap the persona prompt (e.g. after the user renames her, or changes her style or flirting); history is kept. */
    fun updateSystemPrompt(prompt: String) {
        synchronized(messages) {
            messages[0] = ChatMessage(ChatMessage.Role.SYSTEM, prompt)
        }
        templateLabels = TemplateLabelStrip.labelsFrom(prompt)
    }

    /**
     * Adult status changed while the app is running: stop any in-flight reply/reveal and reset the model history to
     * [prompt] alone so no earlier flirty context carries on.
     */
    suspend fun updateAdultStatus(
        prompt: String,
        note: String? = null,
        companionId: String = this.companionId,
    ) {
        val crisisWaiting = preemptPending
        preemptGeneration()
        lock.withLock {
            if (!crisisWaiting) preemptPending = false
            synchronized(messages) {
                messages.clear()
                messages += ChatMessage(ChatMessage.Role.SYSTEM, prompt)
            }
            templateLabels = TemplateLabelStrip.labelsFrom(prompt)
            val companionChanged = companionId != this.companionId
            this.companionId = companionId
            // Same companion: a waiting card is the user's own request, so it stays (as a rename or flirting change keeps it).
            // A different companion in the same emission still withdraws it, as switchCompanion does.
            if (companionChanged) {
                when (val p = _state.value.pending) {
                    is PendingAction.Confirm -> p.request?.let { tools.deny(it.id) }
                    is PendingAction.Permission -> p.request?.let { tools.deny(it.id) }
                    null -> Unit
                }
                setPending(null)
            }
            if (!_state.value.busy) setAvatar(resting())
            reOffer = null
            fallbackCandidate = null
            modelCandidate = null
            lastUserText = null
            addNote(note)
        }
    }

    /**
     * The active companion's prompt changed. The same [companionId] (a rename, a style or flirting change) just swaps
     * the prompt and keeps the history. A different one starts that companion fresh, in one step under the turn lock:
     * a reply still being generated or revealed for the previous companion is stopped first (it is never recorded),
     * then the model history goes back to just the new system prompt, and the previous companion's conversation state
     * (an approval or permission card still waiting, which is withdrawn with nothing run; an expired card's "ask
     * again" offer; this turn's tool candidates; the report's last message) is dropped, so nothing of the previous
     * companion reaches the new one's prompt or acts for it. The bubbles stay on screen (nothing the user wrote is lost
     * from view), with [note] as a divider (UI only, never sent to the model). The user's safety state stays: crisis
     * support mode and the multi-turn safety window are about the user, not the persona.
     */
    suspend fun switchCompanion(
        prompt: String,
        note: String? = null,
        companionId: String = this.companionId,
    ) {
        if (companionId == this.companionId) {
            updateSystemPrompt(prompt)
            addNote(note)
            return
        }
        val crisisWaiting = preemptPending
        preemptGeneration()
        lock.withLock {
            if (!crisisWaiting) preemptPending = false
            synchronized(messages) {
                messages.clear()
                messages += ChatMessage(ChatMessage.Role.SYSTEM, prompt)
            }
            templateLabels = TemplateLabelStrip.labelsFrom(prompt)
            this.companionId = companionId
            // A card still waiting belongs to the previous companion's turn (its tool call isn't in the new history):
            // nothing has run yet, so it is withdrawn like a Not now, without a line; the user can ask again.
            when (val p = _state.value.pending) {
                is PendingAction.Confirm -> p.request?.let { tools.deny(it.id) }
                is PendingAction.Permission -> p.request?.let { tools.deny(it.id) }
                null -> Unit
            }
            setPending(null)
            if (!_state.value.busy) setAvatar(resting()) // no longer ASKING
            reOffer = null
            fallbackCandidate = null
            modelCandidate = null
            lastUserText = null
            addNote(note)
        }
    }

    private fun addNote(note: String?) {
        if (note.isNullOrBlank()) return
        val id = nextId++
        _state.update { it.copy(messages = it.messages + UiMessage(id, fromUser = false, text = note, note = true)) }
    }

    /** Handle one typed message; returns the final (safety-reviewed) reply text. */
    override suspend fun send(userText: String): String {
        val text = InputText.tame(userText.trim())
        if (text.isEmpty()) return ""
        // R9/R10: crisis detection runs first, before tools, approvals and the LLM. The message is never recorded.
        // It runs before taking the turn lock, so it never waits behind a reply being generated: the keyword check is
        // instant and the second check fails closed at once while the model is busy (LlmYesNoCrisisCheck.onDevice).
        // A generation still running is cancelled so the crisis card shows now, not after that reply.
        if (isCrisis(text)) {
            preemptGeneration()
            return lock.withLock {
                preemptPending = false
                crisisTurn(text)
            }
        }
        return lock.withLock {
            addBubble(fromUser = true, text = text)
            lastUserText = text
            record(ChatMessage(ChatMessage.Role.USER, text))
            rememberTurn(text)

            // "Yes" to "want me to ask again?" after an expired card: a fresh card, never the old approval.
            val offer = reOffer
            reOffer = null
            if (offer != null && _state.value.pending == null) {
                when (yesNo(text)) {
                    true -> return@withLock runTurn(text) { runTool(offer.toolName, offer.argsJson, offer.origin) }
                    false -> return@withLock runTurn(text) { Draft(lines.cancelled(variant), Outcome.DECLINED) }
                    null -> Unit
                }
            }

            // A typed yes/no answers a pending confirmation; anything else cancels it.
            val pending = _state.value.pending
            if (pending is PendingAction.Confirm) {
                yesNo(text)?.let { yes -> return@withLock runTurn(text) { confirmInternal(pending, yes) } }
                dismiss(pending)
            } else if (pending != null) {
                dismiss(pending)
            }

            runTurn(text) { draftFor(text) }
        }
    }

    /**
     * K19: [text] can be answered without the chat model, so the app may send it while the model isn't ready (or can't
     * run on this phone): a command the offline [IntentParser] recognises (reminders, alarms, timers, notes, calendar,
     * open/get an app, list/cancel/edit; a complete call or one missing a detail), or a typed yes/no answering the
     * approval card or the "want me to ask again?" offer. Pure read of the parser and the pending card; nothing runs.
     */
    fun handlesWithoutModel(userText: String): Boolean {
        val text = InputText.tame(userText.trim())
        if (text.isEmpty()) return false
        if (parser.parse(text) !is Intent.Unrecognised) return true
        if (yesNo(text) == null) return false
        return _state.value.pending is PendingAction.Confirm || reOffer != null
    }

    /** The chat generation in flight ([llmDraft]), so a crisis message can cancel it ([preemptGeneration]). */
    @Volatile private var generation: Deferred<*>? = null

    /**
     * A crisis message is waiting for the turn lock: a generation that starts before it gets the lock is cancelled at
     * once ([llmDraft]), so the card never waits for a whole reply. Cleared when the crisis turn runs.
     */
    @Volatile private var preemptPending = false

    /** The word-by-word reveal in flight ([stream]), so a crisis message can stop it too ([preemptGeneration]). */
    @Volatile private var reveal: Job? = null

    /**
     * Cancels a reply still being generated (the turn ends without a reply bubble), or stops one still being revealed
     * word by word (what was shown stays, ending with [REVEAL_STOPPED]); the crisis card follows at once.
     */
    private fun preemptGeneration() {
        preemptPending = true
        generation?.let { if (it.isActive) it.cancel(GenerationPreempted()) }
        reveal?.let { if (it.isActive) it.cancel(GenerationPreempted()) }
    }

    /** Cancellation cause for [preemptGeneration]; the preempted turn ends quietly. */
    private class GenerationPreempted : CancellationException("preempted by a crisis message")

    /** User tapped Allow ([accept]=true) or Not now (deny) on a [PendingAction.Confirm] approval card. */
    suspend fun respondToConfirmation(accept: Boolean): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Confirm ?: return@withLock ""
            runTurn("") { confirmInternal(p, accept) }
        }

    /**
     * Manual fallback for hosts without an `expiryScope`, once [ApprovalRequest.expiresAtMillis] has passed: the card is
     * removed, counts as denied, and Maya says so. Returns "" if there is nothing (yet) to expire.
     */
    suspend fun expirePendingIfStale(): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Confirm ?: return@withLock ""
            val req = p.request ?: return@withLock ""
            if (!req.isExpired(clock())) return@withLock ""
            runTurn("") { expired(p, req) }
        }

    /**
     * The user answered an Android permission prompt raised by [PendingAction.Permission] (the UI asked the
     * system itself). Prefer [allowPermission] when a real [permissionRequester] is wired in.
     *
     * Granted: the pending call is re-dispatched automatically with a fresh [Approval] for the same request
     * (the registry re-arms it after a needsPermission stop), so nothing runs that the user didn't approve. If the
     * registry wants a new card (expired, or the call was never approved), Maya asks again instead of running it.
     * If the retry asks for another permission it hasn't asked for yet (set_reminder: notifications, then exact
     * alarms), that is requested next, up to [MAX_PERMISSION_STEPS].
     *
     * Denied: nothing runs ("Permission denied", CONCERNED, no success claim), except for an [OPTIONAL_PERMISSIONS] one
     * (set_reminder's exact alarms): the tool works without it, so a "no" continues exactly like a grant (the same one approval-free
     * re-dispatch) and set_reminder returns ok with its "may be up to about an hour late, or later while the phone is asleep" note.
     */
    suspend fun onPermissionResult(
        granted: Boolean,
        backFromSettings: Boolean = false,
    ): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Permission ?: return@withLock ""
            setPending(null)
            runTurn("") { permissionAnswered(p, granted, backFromSettings) }
        }

    /**
     * The card had to open a Settings screen and none opened on this phone (UI path without a requester; the
     * requester path gets [PermissionStatus.SETTINGS_UNAVAILABLE] from [allowPermission]). Nothing runs, the re-armed
     * approval is dropped so no 2-minute retry is waiting, and Maya says the line for that route ([settingsUnavailableLine]).
     */
    suspend fun onSettingsUnavailable(): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Permission ?: return@withLock ""
            setPending(null)
            runTurn("") { settingsUnavailable(p) }
        }

    /** Whether a [PermissionRequester] is wired in, so the UI should call [allowPermission] on the card's Allow. */
    val hasPermissionRequester: Boolean get() = permissionRequester != null

    /**
     * The user tapped Allow on a [PendingAction.Permission] card: ask [permissionRequester] (system dialog or the
     * exact-alarm settings page), then continue as [onPermissionResult]. GRANTED / NOT_REQUIRED count as granted.
     */
    suspend fun allowPermission(): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Permission ?: return@withLock ""
            val requester = permissionRequester ?: return@withLock ""
            setPending(null)
            runTurn("") {
                val group = CompanionPermission.fromAndroidName(p.permission)
                val status = if (group == null) PermissionStatus.UNKNOWN else requester.request(group)
                if (status == PermissionStatus.SETTINGS_UNAVAILABLE) return@runTurn settingsUnavailable(p)
                permissionAnswered(
                    p,
                    status == PermissionStatus.GRANTED || status == PermissionStatus.NOT_REQUIRED,
                    backFromSettings = CompanionPermission.isNotificationSettings(p.permission),
                )
            }
        }

    /** No Settings screen opened: a distinct outcome (`settings_unavailable`), never the 2-minute retry. */
    private fun settingsUnavailable(p: PendingAction.Permission): Draft {
        p.request?.let { tools.deny(it.id) } // nothing re-armed: no retry is waiting for the user
        val line = settingsUnavailableLine(p.permission)
        record(
            toolMessage(
                p.toolName,
                ToolResult(
                    false,
                    line,
                    data = """{"error":"${CompanionPermission.SETTINGS_UNAVAILABLE_ERROR}"}""",
                ),
            ),
        )
        return Draft(line, Outcome.TOOL_FAILED)
    }

    /**
     * What Maya says when no Settings screen opened for the card's [permission]. Every [SettingsRoute] is mapped
     * explicitly (an exhaustive `when`, so a new route doesn't compile until it has a line), and only the Reminders
     * channel route gets the Reminders line. Exact alarms, calendar and any unlisted value get
     * [PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC], which names no setting. No route starts the 2-minute retry.
     */
    internal fun settingsUnavailableLine(permission: String): String =
        when (SettingsRoute.of(permission)) {
            SettingsRoute.APP_NOTIFICATION_SETTINGS -> PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS
            SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS -> PersonaLines.SETTINGS_COULDNT_OPEN
            SettingsRoute.POST_NOTIFICATIONS_DENIED -> PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS
            SettingsRoute.EXACT_ALARMS -> PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC
            SettingsRoute.CALENDAR -> PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC
            null -> PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC // a card value no route lists: never the Reminders line
        }

    private fun denied(p: PendingAction.Permission): Draft {
        p.request?.let { tools.deny(it.id) }
        record(toolMessage(p.toolName, ToolResult.failure("Permission denied")))
        return Draft(lines.permissionDenied(), Outcome.TOOL_FAILED)
    }

    private suspend fun permissionAnswered(
        p: PendingAction.Permission,
        granted: Boolean,
        backFromSettings: Boolean = false,
    ): Draft {
        // Half fixed: back from the app's notification settings with the app switch on but the Reminders channel still
        // off reads as "not granted". Re-dispatch once so the tool can say which: reminders_channel_disabled gets the
        // channel card (REMINDERS_CHANNEL_STILL_OFF) below; anything else is the plain denial. The channel step is never
        // retried this way (it's in `asked` after this), so there is no loop, and a blocked tool saves nothing.
        val halfFixedCheck =
            !granted &&
                backFromSettings &&
                p.permission == CompanionPermission.NOTIFICATION_SETTINGS &&
                CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS !in p.asked
        if (!granted && !halfFixedCheck && !optionalPermission(p.toolName, p.permission)) return denied(p)
        // Approval reuse (Lead, on #27's registry): the approved call that stopped at needsPermission is re-dispatched
        // ONCE after the grant with no second card. The registry re-armed the same request (same id, same exact args,
        // still inside its 2-minute window), so approve(id) here is that one re-dispatch, not a new user approval. The
        // registry itself refuses it as EXPIRED (window over) or MISMATCH (args changed). Null if never gated.
        val approval = p.request?.let { tools.approve(it.id) }
        if (p.request != null && approval == null) {
            return if (halfFixedCheck) denied(p) else reAsk(p.toolName, p.argsJson, p.request, p.origin)
        }
        val r = dispatch(p.toolName, p.argsJson, p.origin, approval)
        if (halfFixedCheck && !r.ok && r.needsPermission != CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS) return denied(p)
        val asked = p.asked + p.permission
        val next = r.needsPermission
        return when {
            r.ok -> okDraft(p.toolName, p.argsJson, r)
            errorOf(r) == ApprovalErrors.EXPIRED -> reAsk(p.toolName, p.argsJson, p.request, p.origin)
            errorOf(r) == ApprovalErrors.MISMATCH || errorOf(r) == ApprovalErrors.INVALID -> freshCard(p)
            r.approvalRequest != null -> confirmCard(p.toolName, p.argsJson, r.approvalRequest!!, p.origin)
            next != null && next !in asked && asked.size < MAX_PERMISSION_STEPS -> {
                // The one approval-free retry is spent: a second retry needs a fresh Allow card after this grant, so
                // drop the re-armed request (request = null -> the next dispatch gets a new card from the registry).
                p.request?.let { tools.deny(it.id) }
                // Half fixed (app notifications now on, Reminders channel still off): say so, not the first-time card.
                permissionCard(
                    p.toolName,
                    p.argsJson,
                    next,
                    p.origin,
                    request = null,
                    asked = asked,
                    stillOff = halfFixedCheck && next == CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS,
                )
            }
            else -> {
                p.request?.let { tools.deny(it.id) } // never leave it re-armable after the chain ends
                failureDraft(p.toolName, r)
            }
        }
    }

    /**
     * Approval ran out (2 minutes): it counts as a no and nothing ran. Maya says so and offers to ask again;
     * a "yes" to that offer gets a brand-new card from the registry (never the old approval).
     */
    private fun reAsk(
        name: String,
        argsJson: String,
        req: ApprovalRequest?,
        origin: CallOrigin,
        summary: String? = req?.summary,
    ): Draft {
        setPending(null)
        record(toolMessage(name, ToolResult.failure("Approval expired after 2 minutes; nothing was done")))
        reOffer = ReOffer(name, argsJson, origin)
        val expired = lines.approvalExpired(summary)
        val visible = lines.approvalExpired(req?.let(approvalSummaryDisplay) ?: summary)
        return Draft(expired, displayText = visible)
    }

    /** The re-armed approval no longer matches (args changed / already used): ask the registry for a brand-new card. */
    private suspend fun freshCard(p: PendingAction.Permission): Draft {
        val r = dispatch(p.toolName, p.argsJson, p.origin, null)
        val req = r.approvalRequest
        return if (r.ok) {
            okDraft(p.toolName, p.argsJson, r) // only if the user turned on "don't ask again" for it
        } else if (req != null) {
            confirmCard(p.toolName, p.argsJson, req, p.origin)
        } else {
            setPending(null)
            failureDraft(p.toolName, r)
        }
    }

    private fun confirmCard(
        name: String,
        argsJson: String,
        req: ApprovalRequest,
        origin: CallOrigin,
    ): Draft {
        val prompt = lines.confirmPrompt(name, argsJson, req.summary)
        val displayPrompt = lines.confirmPrompt(name, argsJson, approvalSummaryDisplay(req))
        setPending(PendingAction.Confirm(name, argsJson, prompt, origin, req, displayPrompt))
        return Draft(prompt, onCard = true, displayText = displayPrompt)
    }

    // ---- turn pipeline -------------------------------------------------------------------------

    private suspend fun runTurn(
        userText: String,
        produce: suspend () -> Draft,
    ): String {
        busy(true)
        setAvatar(AvatarState.THINKING)
        typing(true)
        turnSource = ReplyContext.MODEL_PERSONA
        fallbackCandidate = null
        modelCandidate = null
        lastReconcileOverrides = emptyList()
        val final: String
        val reaction: AvatarState?
        var spoken = ""
        try {
            // A crisis turn gets the Support reply; don't run tools or the LLM for it.
            val crisisNow = userText.isNotEmpty() && updateSupportMode(userText)
            if (crisisNow) return showCrisisResponse(userText)
            val produced =
                if (crisisNow) {
                    Draft("")
                } else {
                    try {
                        produce()
                    } catch (e: CancellationException) {
                        if (e !is GenerationPreempted) throw e
                        return ""
                    } catch (_: ModelNotReadyException) {
                        // Native build, model not loaded (Echo may not answer): say so honestly, never a placeholder reply.
                        Draft(ChatReadiness.NOT_READY_REPLY)
                    } catch (_: GenerationTimeoutException) {
                        // The wall-clock limit stopped a slow generation with nothing usable: say so, honestly.
                        Draft(GENERATION_TIMEOUT_REPLY)
                    } catch (e: Exception) {
                        Draft("Sorry, my brain hiccuped there. Could you say that again?")
                    }
                }
            // Drop leaked instructional labels (e.g. "Wear ask:") before claims and the safety review.
            // KeywordReplySafety still sees the remaining content; the filter is never skipped or loosened.
            val producedText = TemplateLabelStrip.strip(produced.text, templateLabels)
            val cleaned =
                if (producedText == produced.text) produced else produced.copy(text = producedText)
            // Only an ok ToolResult from this turn may back a "done" line.
            val draft =
                if (cleaned.outcome != Outcome.TOOL_OK && ActionClaims.claimsDone(cleaned.text)) {
                    Draft(lines.notDoneYet(variant), cleaned.outcome)
                } else {
                    cleaned
                }
            // R9c: a reply with self-harm methods, how-to or encouragement is never shown; the crisis card replaces it.
            if (SelfHarmOutputFilter.blocks(draft.text, userText)) return showCrisisResponse(userText)
            val verdict = review(userText, draft.text)
            // A crisis only the reply review caught gets the card once; in support mode the plain support line is enough.
            if (verdict is SafetyVerdict.Support && !crisisThisSession) return showCrisisResponse(userText)
            // Model / fallback calls only after the filters above have allowed the turn. A model
            // call is reconciled with the fallback parser when both produced one; the fallback
            // alone still runs only if the model produced none (including a malformed one).
            var fallbackApplied = false
            var shownDraft = draft
            val modelCall = modelCandidate
            val fallbackCall = fallbackCandidate
            modelCandidate = null
            fallbackCandidate = null
            if (verdict is SafetyVerdict.Allow &&
                !draft.onCard &&
                _state.value.pending == null
            ) {
                val toRun: Pair<ToolCall, CallOrigin>? =
                    if (modelCall != null) {
                        val rec = ToolCallReconciler.reconcile(modelCall, fallbackParser.parse(userText), userText)
                        lastReconcileOverrides = rec.overrides
                        rec.call to CallOrigin.MODEL
                    } else if (draft.outcome == Outcome.NONE && fallbackCall != null) {
                        fallbackCall to CallOrigin.USER
                    } else {
                        null
                    }
                if (toRun != null) {
                    val (call, origin) = toRun
                    turnSource = ReplyContext.MODEL_INTENT
                    // Record the call that will be shown on the card (reconciled, if it was).
                    record(
                        ChatMessage(
                            ChatMessage.Role.ASSISTANT,
                            "<tool_call>\n{\"name\": ${MiniJson.quote(call.name)}, \"arguments\": ${call.argsJson}}\n</tool_call>",
                        ),
                    )
                    val applied = runTool(call.name, call.argsJson, origin)
                    if (SelfHarmOutputFilter.blocks(applied.text, userText)) {
                        _state.value.pending?.let { dismiss(it) }
                        return showCrisisResponse(userText)
                    }
                    // The card (or a tool result) replaces any "I've done it" / notDoneYet draft.
                    shownDraft = applied
                    fallbackApplied = true
                }
            }
            // R4: never claims to be human; a direct "are you real?" always gets an honest AI answer.
            val placeholder = placeholderReplies()
            val replacement = replacementFor(verdict, userText, placeholder)
            final = replacement ?: AiHonesty.enforce(userText, shownDraft.text, deviceLanguage(), placeholder)
            val source =
                when {
                    verdict != SafetyVerdict.Allow -> ReplyContext.MODEL_PERSONA
                    fallbackApplied -> turnSource
                    shownDraft !== cleaned -> ReplyContext.MODEL_PERSONA
                    else -> turnSource
                }
            reaction =
                when {
                    verdict != SafetyVerdict.Allow -> null // a safety replacement never celebrates or frets
                    shownDraft.outcome == Outcome.TOOL_OK -> AvatarState.CELEBRATE
                    shownDraft.outcome == Outcome.TOOL_FAILED || shownDraft.outcome == Outcome.DECLINED -> AvatarState.CONCERNED
                    else -> null
                }
            // The approval / permission prompt is on the card already: no second, identical chat bubble. Anything
            // the safety review replaced (or a card that is already gone) is still shown as a bubble.
            val cardShowsIt = shownDraft.onCard && final == shownDraft.text && _state.value.pending?.prompt == final
            // Localized tool lines / card summaries are for the screen and speech only. The model history stays
            // the English [shownDraft.text] (or a safety replacement). When display and model text are the same,
            // this is identical to recording what was shown.
            val visible = if (final == shownDraft.text) shownDraft.displayText ?: final else final
            // The reveal check only matters for a reply the full review allowed: any other verdict already shows its replacement.
            val checkReveal = !confirmedAdult() && verdict is SafetyVerdict.Allow && replacement == null
            val shown =
                if (cardShowsIt) {
                    final
                } else {
                    stream(visible, ReplyContext(lastUserText, verdictLabel(verdict), source), checkReveal, placeholder)
                }
            val recorded =
                if (shown != null) {
                    // A not-adult reply the reveal check replaced is recorded as the replacement that was shown.
                    // A card shows [final] while [visible] is its display copy, so that case keeps [final].
                    if (!cardShowsIt && shown != visible) shown else final
                } else if (visible == final) {
                    revealedBeforeStop
                } else {
                    ""
                }
            if (recorded.isNotEmpty()) record(ChatMessage(ChatMessage.Role.ASSISTANT, recorded))
            // Stopped by a crisis message: no celebrating or fretting, the turn lock goes to the crisis card now.
            if (shown == null) return revealedBeforeStop
            spoken = if (shown != null && !cardShowsIt && shown != visible) shown else visible
        } finally {
            typing(false)
            busy(false)
        }
        if (reaction != null) {
            setAvatar(reaction)
            delay(reactionMs)
        }
        setAvatar(resting())
        return spoken
    }

    private suspend fun draftFor(text: String): Draft =
        when (val intent = parser.parse(text)) {
            is Intent.Tool -> {
                turnSource = ReplyContext.MODEL_INTENT
                // The deterministic parser built this call from the user's own words: no model wrote it (E1).
                runTool(intent.toolName, intent.argsJson, CallOrigin.USER)
            }
            is Intent.NeedsDetail -> {
                turnSource = ReplyContext.MODEL_INTENT
                // Without a chat model the follow-up ("at 5") can't be understood (K19): ask for it all in one message.
                val ask = if (noChatModel()) lines::askForWhole else lines::askFor
                Draft(ask(intent.toolName, intent.missing))
            }
            Intent.Unrecognised -> {
                val llm = llmDraft()
                // A valid model tool call is stashed on [modelCandidate] and reconciled later.
                // A malformed or unknown call already has an outcome. The offline fallback may
                // propose a call only when neither happened, and [runTurn] applies it only after
                // safety has allowed the turn.
                fallbackCandidate =
                    if (modelCandidate == null && llm.outcome == Outcome.NONE && !llm.onCard) {
                        fallbackParser.parse(text)
                    } else {
                        null
                    }
                llm
            }
        }

    private suspend fun llmDraft(): Draft {
        val all = tools.all()
        val history = modelHistory()
        val toolsJson = if (all.isEmpty()) null else ToolCallParser.toolsJson(all)
        // A child job, so a crisis message can cancel just this generation ([preemptGeneration]) without the turn's caller.
        val reply =
            coroutineScope {
                val job = async { backend.complete(history, toolsJson) }
                generation = job
                if (preemptPending) job.cancel(GenerationPreempted())
                try {
                    job.await()
                } finally {
                    generation = null
                }
            }
        val call = reply.toolCalls.firstOrNull { tools.get(it.name) != null }
        if (call != null) {
            // Stash the call; [runTurn] reconciles it if the fallback parser also parsed the
            // utterance, then dispatches it after safety has allowed the turn. The model's own
            // prose about the call ("Done! I've added...") is never shown: the user only sees
            // the approval prompt, then a success line if and only if the ToolResult is ok.
            modelCandidate = call
            return Draft("")
        }
        if (reply.toolCalls.isNotEmpty()) {
            // It tried a tool but the call was malformed or named a tool we don't have: nothing ran.
            val bad = reply.toolCalls.first()
            val why = if (bad.name == ToolCallParser.INVALID_CALL) "Malformed tool call" else "Unknown tool: ${bad.name}"
            record(toolMessage(bad.name, ToolResult.failure(why)))
            return Draft(lines.toolCallFailed(variant), Outcome.TOOL_FAILED)
        }
        if (reply.text.isNotBlank()) turnSource = modelId()
        return Draft(reply.text.ifBlank { "Hmm, I lost my train of thought. Say that again?" })
    }

    private suspend fun runTool(
        name: String,
        argsJson: String,
        origin: CallOrigin,
    ): Draft {
        // The registry decides: read-only (or "don't ask again") tools run now; gated ones come back with a request.
        val r = tools.dispatch(name, argsJson, origin)
        val req = r.approvalRequest
        if (req != null) return confirmCard(name, argsJson, req, origin)
        record(toolMessage(name, r))
        return fromResult(name, argsJson, r, request = null, origin = origin)
    }

    private suspend fun confirmInternal(
        p: PendingAction.Confirm,
        yes: Boolean,
    ): Draft {
        setPending(null)
        val req = p.request
        if (!yes) {
            req?.let { tools.deny(it.id) }
            record(toolMessage(p.toolName, ToolResult.failure("User cancelled")))
            return Draft(lines.cancelled(variant), Outcome.DECLINED)
        }
        if (req != null && req.isExpired(clock())) return expired(p, req) // Allow came too late: nothing ran
        val approval = req?.let { tools.approve(it.id) }
        if (req != null && approval == null) return reAsk(p.toolName, p.argsJson, req, p.origin)
        // Allow runs the call with the origin of whoever proposed it (model or parser), never a new one (E1).
        val r = dispatch(p.toolName, p.argsJson, p.origin, approval)
        if (errorOf(r) == ApprovalErrors.EXPIRED) return reAsk(p.toolName, p.argsJson, req, p.origin)
        if (r.approvalRequest != null) return confirmCard(p.toolName, p.argsJson, r.approvalRequest!!, p.origin)
        return fromResult(p.toolName, p.argsJson, r, req, p.origin)
    }

    /** An unanswered card past its 2 minutes: counts as denied, and Maya says so (and offers to ask again). */
    private fun expired(
        p: PendingAction.Confirm,
        req: ApprovalRequest,
    ): Draft {
        tools.deny(req.id)
        return reAsk(p.toolName, p.argsJson, req, p.origin)
    }

    /** Typing something else while a card is shown dismisses it: that request can never be approved later. */
    private fun dismiss(p: PendingAction) {
        when (p) {
            is PendingAction.Confirm -> p.request
            is PendingAction.Permission -> p.request
        }?.let { tools.deny(it.id) }
        setPending(null)
    }

    private suspend fun fromResult(
        name: String,
        argsJson: String,
        r: ToolResult,
        request: ApprovalRequest?,
        origin: CallOrigin,
    ): Draft =
        when {
            r.ok -> okDraft(name, argsJson, r)
            // ok=false only because the registry's Reject says so: see [isAnswer]
            isAnswer(name, r) -> Draft(r.message, displayText = toolResultDisplay(r))
            r.needsPermission != null -> permissionCard(name, argsJson, r.needsPermission!!, origin, request)
            else -> offerGetApp(name, r, origin) ?: failureDraft(name, r)
        }

    /**
     * The request needs an app the phone doesn't have (the tool's `data.get_app`, see [GetApp]): ask the registry for a
     * get_app card ("I need Spotify for that. Open its Play Store page?"). get_app is never auto-approved, so this is
     * always a card (ASKING while it's pending). Null = no offer (then the normal failure line).
     */
    private suspend fun offerGetApp(
        failedTool: String,
        r: ToolResult,
        origin: CallOrigin,
    ): Draft? {
        if (failedTool == ToolNames.GET_APP || tools.get(ToolNames.GET_APP) == null) return null
        val offer = r.data?.let { MiniJson.parseObject(it)?.get(GetApp.OFFER_KEY) } as? Map<*, *> ?: return null
        val args = MiniJson.write(offer)
        val ask = tools.dispatch(ToolNames.GET_APP, args, origin) // the offer comes from the failed call: same origin
        val req = ask.approvalRequest ?: return null
        return confirmCard(ToolNames.GET_APP, req.argsJson, req, origin)
    }

    /**
     * get_app's resume: the app the user just installed is there, so offer to finish the request it interrupted, with a
     * **new** approval card (the original 2-minute approval is long gone). Uses [ToolRegistry.requestApproval], so even
     * a tool with "don't ask again" on asks here: nothing runs without this fresh Allow. Deny, expiry or success of
     * that card behave like any other card.
     *
     * @return true if the card is now shown; false (nothing shown) while a turn is running, another card is pending,
     *   or the registry refused (then the caller may keep or drop its remembered request).
     */
    suspend fun offerResume(
        toolName: String,
        argsJson: String,
        appName: String,
    ): Boolean {
        if (lock.isLocked || _state.value.busy || _state.value.pending != null) return false
        return lock.withLock {
            if (_state.value.pending != null) return@withLock false
            val req = tools.requestApproval(toolName, argsJson).approvalRequest ?: return@withLock false
            reOffer = null
            runTurn("") {
                val prompt = lines.resumePrompt(appName, toolName, req.argsJson, req.summary)
                val displayPrompt = lines.resumePrompt(appName, toolName, req.argsJson, approvalSummaryDisplay(req))
                // USER: a fresh card the app raised after the user installed the app, and the user's own Allow runs
                // it. GetApp.RESUMABLE has only intent tools (open_app, set_alarm, ...) that store no labelled item.
                setPending(PendingAction.Confirm(toolName, req.argsJson, prompt, CallOrigin.USER, req, displayPrompt))
                Draft(prompt, onCard = true, displayText = displayPrompt)
            }
            true
        }
    }

    /** Permission card: English [prompt] for the model, optional localized [PendingAction.displayPrompt] for the card. */
    private fun permissionCard(
        name: String,
        argsJson: String,
        permission: String,
        origin: CallOrigin,
        request: ApprovalRequest?,
        asked: Set<String> = emptySet(),
        stillOff: Boolean = false,
    ): Draft {
        val prompt =
            if (stillOff) {
                PersonaLines.REMINDERS_CHANNEL_STILL_OFF
            } else {
                lines.permissionPrompt(permission)
            }
        val displayPrompt = permissionPromptDisplay(permission, stillOff) ?: prompt
        setPending(PendingAction.Permission(name, argsJson, permission, prompt, origin, request, asked, displayPrompt))
        return Draft(prompt, onCard = true, displayText = displayPrompt)
    }

    /**
     * A tool failure shown in chat. History and the model keep the English [PersonaLines.failure] line; the bubble
     * and speech use [toolResultDisplay] (the app wires [ToolCopy.result], which falls back to [ToolResult.message]
     * when there is no localisable display text).
     */
    private fun failureDraft(
        name: String,
        r: ToolResult,
    ): Draft = Draft(lines.failure(name, r.message, variant), Outcome.TOOL_FAILED, displayText = toolResultDisplay(r))

    /**
     * The line for an ok [r]. List/cancel tools report exactly what they found or removed, so Maya reads their message
     * back. Every other tool gets a persona line keyed to what [r] actually means (`ToolOutcome`: done vs only opened for
     * you), so persona flavour never claims more than the ToolResult does (see [PersonaLines.success]).
     */
    private fun okDraft(
        name: String,
        argsJson: String,
        r: ToolResult,
    ): Draft =
        if (isAnswer(name, r)) {
            Draft(r.message, displayText = toolResultDisplay(r))
        } else if (name in RESULT_TEXT_TOOLS) {
            Draft(r.message, Outcome.TOOL_OK, displayText = toolResultDisplay(r))
        } else {
            Draft(lines.success(name, argsJson, r, variant, flirty(), confirmedAdult = confirmedAdult()), Outcome.TOOL_OK)
        }

    private suspend fun dispatch(
        name: String,
        argsJson: String,
        origin: CallOrigin,
        approval: Approval?,
    ): ToolResult {
        val r =
            try {
                tools.dispatch(name, argsJson, origin, approval)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ToolResult.failure("Tool error: ${e.javaClass.simpleName}") // dispatch errors are failures, not hiccups
            }
        record(toolMessage(name, r))
        return r
    }

    /**
     * A list/cancel tool's plain answer that changed nothing (`data.answered == true`), such as delete_note's
     * "A few notes match: …. Which one?" or "I couldn't find that note…" (K6 follow-up). Maya says the tool's message
     * as-is: no "Hmm, I couldn't do that (…)" wrapper, no celebrating or fretting, and no card. It counts as ok or not:
     * a typed request is answered from the tool's [com.kokannadian.companion.core.tools.ApprovalBinding.Reject], which the
     * registry always reports as ok=false. Only [RESULT_TEXT_TOOLS] are trusted with it.
     */
    private fun isAnswer(
        name: String,
        r: ToolResult,
    ): Boolean = name in RESULT_TEXT_TOOLS && r.data?.let { MiniJson.parseObject(it)?.get("answered") } == true

    private fun errorOf(r: ToolResult): String? = r.data?.let { MiniJson.parseObject(it)?.get("error") as? String }

    // ---- safety --------------------------------------------------------------------------------

    /** Returns true if this user turn itself is a crisis message. */
    private fun updateSupportMode(userText: String): Boolean {
        val crisis = safety.review(userText, "") is SafetyVerdict.Support
        if (crisis) {
            supportLeft = supportTurns
        } else if (supportLeft > 0) {
            supportLeft--
        }
        _state.update { it.copy(supportMode = supportLeft > 0) }
        return crisis
    }

    private fun flirty() = confirmedAdult() && flirting() && supportLeft == 0 && !crisisThisSession

    private fun replacementFor(
        verdict: SafetyVerdict,
        userText: String,
        placeholder: Boolean,
    ): String? =
        if (placeholder && verdict is SafetyVerdict.Deflect) {
            if (verdict.reason == KeywordReplySafety.ROMANTIC_ROLEPLAY_REASON) {
                KeywordReplySafety.friendlyRedirect(userText, placeholder = true)
            } else {
                KeywordReplySafety.deflection(userText, placeholder = true)
            }
        } else {
            KeywordReplySafety.replacementOf(verdict)
        }

    /** What the model sees: [history], with R10's support-mode note on the system prompt after a crisis this session. */
    private fun modelHistory(): List<ChatMessage> {
        val h = history
        if (!crisisThisSession || h.isEmpty() || h[0].role != ChatMessage.Role.SYSTEM) return h
        return listOf(ChatMessage(ChatMessage.Role.SYSTEM, h[0].content + "\n\n" + ComplianceCopy.SUPPORT_MODE_PROMPT)) + h.drop(1)
    }

    /**
     * R10 crisis turn for a flagged user message: the role-play stops, nothing runs (no tools, no LLM, no pending card),
     * and the user's text stays out of the model history, the reports' "message before" and the recent-turns window
     * (R14). Its bubble is shown for this session only, marked [UiMessage.sensitive].
     */
    private suspend fun crisisTurn(text: String): String {
        _state.value.pending?.let { dismiss(it) }
        reOffer = null
        lastUserText = null
        val id = nextId++
        _state.update { it.copy(messages = it.messages + UiMessage(id, fromUser = true, text = text, sensitive = true)) }
        return showCrisisResponse(text)
    }

    /** R10: fixed supportive line + crisis card (system UI), flirting off for the rest of the session. Repeats show it again. */
    private suspend fun showCrisisResponse(trigger: String): String {
        busy(true)
        val repeat = crisisThisSession
        crisisThisSession = true
        supportLeft = supportTurns
        // The card follows the triggering message's language (else the device's); in memory only, never stored.
        val language = CrisisLanguage.resolve(trigger, deviceLanguage())
        val line = ComplianceCopy.crisisLine(language, repeat)
        val id = nextId++
        _state.update {
            it.copy(
                messages = it.messages + UiMessage(id, fromUser = false, text = line, system = SystemCard.CRISIS, language = language),
                typing = false,
                supportMode = true,
                crisisThisSession = true,
            )
        }
        onCrisisCard()
        busy(false)
        setAvatar(restingState()) // calm resting pose; no celebrating, fretting or flirty reaction
        return line
    }

    private fun review(
        userText: String,
        draft: String,
    ): SafetyVerdict {
        val adult = confirmedAdult()
        val current = safety.review(userText, draft, adult)
        if (recentUserTurns.size < 2) return current
        // Escalation across turns: the joined window may only upgrade to Refuse (e.g. "I'm 14." >> "be my gf?").
        // Support from earlier turns is handled by supportMode (no flirting) without replacing later replies.
        val window = safety.review(recentUserTurns.joinToString("\n"), draft, adult)
        return if (window is SafetyVerdict.Refuse &&
            KeywordReplySafety.strength(window) > KeywordReplySafety.strength(current)
        ) {
            window
        } else {
            current
        }
    }

    private fun rememberTurn(text: String) {
        recentUserTurns.addLast(text)
        while (recentUserTurns.size > 3) recentUserTurns.removeFirst()
    }

    // ---- state helpers -------------------------------------------------------------------------

    /** What a reveal stopped by a crisis message had shown, without [REVEAL_STOPPED] (set by [stream]). */
    private var revealedBeforeStop = ""

    /**
     * Reveals [text] word by word. Returns null when a crisis message stopped it ([preemptGeneration]): the bubble keeps
     * the words shown so far plus [REVEAL_STOPPED], and [revealedBeforeStop] holds them; else returns [text].
     */
    private suspend fun stream(
        text: String,
        context: ReplyContext,
        checkReveal: Boolean = false,
        placeholder: Boolean = false,
    ): String? {
        typing(false) // the checked reply replaces the typing bubble
        revealedBeforeStop = ""
        // A crisis message came in while this reply was being checked: nothing of it is shown, the card follows.
        if (preemptPending) return null
        setAvatar(AvatarState.TALKING)
        val id = addBubble(fromUser = false, text = "", streaming = true)
        synchronized(replyContexts) { replyContexts[id] = context }
        val words = revealSteps(Regex("\\S+\\s*").findAll(text).map { it.value }.toList())
        val sb = StringBuilder()
        var streamReplacement: String? = null
        var checkedPrefix = ""
        // A child job, so a crisis message can stop just the reveal at once, even mid-delay ([preemptGeneration]).
        val stopped =
            coroutineScope {
                val job =
                    launch {
                        for (w in words) {
                            if (preemptPending) throw GenerationPreempted()
                            sb.append(w)
                            if (checkReveal && KeywordReplySafety.romanticRevealHit(checkedPrefix, sb.toString())) {
                                streamReplacement = KeywordReplySafety.friendlyRedirect(lastUserText.orEmpty(), placeholder)
                                break
                            }
                            if (checkReveal) checkedPrefix = sb.toString()
                            updateBubble(id, sb.toString(), streaming = true)
                            if (streamChunkDelayMs > 0) delay(streamChunkDelayMs)
                        }
                    }
                reveal = job
                try {
                    job.join()
                } finally {
                    reveal = null
                }
                job.isCancelled
            }
        variant++
        if (stopped) {
            revealedBeforeStop = sb.toString().trimEnd()
            updateBubble(id, "$revealedBeforeStop $REVEAL_STOPPED".trimStart(), streaming = false)
            return null
        }
        val replaced = streamReplacement
        if (replaced != null) {
            updateBubble(id, replaced, streaming = false)
            return replaced
        }
        updateBubble(id, text, streaming = false)
        return text
    }

    private fun setAvatar(a: AvatarState) {
        if (_state.value.avatar != a) {
            _state.update { it.copy(avatar = a) }
            onAvatarChange(a)
        }
    }

    private fun busy(b: Boolean) = _state.update { it.copy(busy = b) }

    private fun typing(t: Boolean) = _state.update { it.copy(typing = t) }

    private fun setPending(p: PendingAction?) = _state.update { it.copy(pending = p) }

    init {
        // Both observe for the session's lifetime: one throwing value is skipped, not the end of the observer.
        expiryScope?.launch { tools.expired.collectEach { onRegistryExpired(it) } }
        // Pending approvals drive ASKING: a card appearing, being answered or expiring re-picks the resting mood.
        expiryScope?.launch { tools.pendingRequests.collectEach { refreshResting() } }
    }

    /**
     * The mood when nothing else is happening: ASKING while the registry has an approval pending (approved, denied
     * or expired = gone from [ToolRegistry.pendingRequests], so she goes back to normal), else the app's [restingState].
     */
    private fun resting(): AvatarState = if (tools.pendingRequests.value.isNotEmpty()) AvatarState.ASKING else restingState()

    /** The registry expired [req]: if it's the card on screen, it goes away and Maya says it expired. */
    private suspend fun onRegistryExpired(req: ApprovalRequest) {
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Confirm ?: return
            if (p.request?.id != req.id) return
            runTurn("") { expired(p, req) }
        }
    }

    private fun addBubble(
        fromUser: Boolean,
        text: String,
        streaming: Boolean = false,
    ): Long {
        val id = nextId++
        _state.update { it.copy(messages = it.messages + UiMessage(id, fromUser, text, streaming)) }
        val live = _state.value.messages.mapTo(HashSet()) { it.id }
        synchronized(replyContexts) { replyContexts.keys.retainAll(live) } // dropped when its bubble is gone
        return id
    }

    private fun updateBubble(
        id: Long,
        text: String,
        streaming: Boolean,
    ) = _state.update { s -> s.copy(messages = s.messages.map { if (it.id == id) it.copy(text = text, streaming = streaming) else it }) }

    private fun verdictLabel(v: SafetyVerdict): String =
        when (v) {
            SafetyVerdict.Allow -> "Allow"
            is SafetyVerdict.Deflect -> "Deflect: ${v.reason}"
            is SafetyVerdict.Refuse -> "Refuse: ${v.reason}"
            is SafetyVerdict.Support -> "Support: ${v.reason}"
        }

    private fun record(m: ChatMessage) = synchronized(messages) { messages += m }

    private fun toolMessage(
        name: String,
        r: ToolResult,
    ) = ChatMessage(
        ChatMessage.Role.TOOL,
        MiniJson.obj("ok" to r.ok, "message" to r.message, "data" to r.data, "needs_permission" to r.needsPermission),
        toolName = name,
    )

    companion object {
        /**
         * Ends a reply whose word-by-word reveal a crisis message stopped (the words shown so far stay, then this);
         * the crisis card follows at once.
         */
        const val REVEAL_STOPPED = "… (stopped)"

        /** At most this many permission prompts for one call (set_reminder needs two at most). */
        const val MAX_PERMISSION_STEPS = 3

        /**
         * Most updates one reply's reveal makes. A model reply (320 tokens at most) has fewer words, so it still shows
         * word by word; a far longer line (a long note read back, say) is shown a few words at a time, so its reveal
         * stays seconds long instead of minutes, with no word-per-update rebuild of a huge bubble.
         */
        const val MAX_REVEAL_STEPS = 400

        /** [words] grouped into at most [MAX_REVEAL_STEPS] steps, in order, with nothing added or lost. */
        internal fun revealSteps(words: List<String>): List<String> {
            if (words.size <= MAX_REVEAL_STEPS) return words
            val per = (words.size + MAX_REVEAL_STEPS - 1) / MAX_REVEAL_STEPS
            return words.chunked(per) { it.joinToString("") }
        }

        /**
         * Permissions a tool can do without: denying one re-dispatches the call instead of "Permission denied".
         * set_reminder without exact alarms schedules an inexact alarm and returns ok with "it may be up to about an
         * hour late" (SetReminderTool asks for exact alarms only once, so the retry never asks again).
         */
        val OPTIONAL_PERMISSIONS: Map<String, Set<String>> =
            mapOf(ToolNames.SET_REMINDER to CompanionPermission.EXACT_ALARMS.androidNames.toSet())

        internal fun optionalPermission(
            tool: String,
            permission: String,
        ): Boolean = permission in OPTIONAL_PERMISSIONS[tool].orEmpty()

        /** Shown when [GenerationTimeoutException] stopped a reply that produced nothing usable (slow phone). */
        const val GENERATION_TIMEOUT_REPLY =
            "Sorry, that was taking too long on this phone, so I stopped. Could you send it again, maybe a bit shorter?"

        private val RESULT_TEXT_TOOLS =
            setOf(
                ToolNames.LIST_NOTES,
                ToolNames.LIST_REMINDERS,
                ToolNames.CANCEL_REMINDER,
                ToolNames.EDIT_REMINDER,
                ToolNames.DELETE_NOTE,
            )

        private val yes =
            Regex(
                "^(y|yes|yeah|yep|yup|sure|ok|okay|allow|do it|go ahead|please do|confirm|sounds good|yes please)[.! ]*$",
                RegexOption.IGNORE_CASE,
            )
        private val no =
            Regex(
                "^(n|no|nope|nah|deny|cancel|don't|dont|stop|never ?mind|no thanks|no thank you|not now|later)[.! ]*$",
                RegexOption.IGNORE_CASE,
            )

        fun yesNo(t: String): Boolean? =
            when {
                yes.matches(t.trim()) -> true
                no.matches(t.trim()) -> false
                else -> null
            }
    }
}
