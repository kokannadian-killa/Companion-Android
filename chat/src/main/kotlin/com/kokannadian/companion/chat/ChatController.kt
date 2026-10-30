package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.intent.Intent
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.chat.llm.ToolCallParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.chat.safety.ReplySafety
import com.kokannadian.companion.chat.safety.SafetyVerdict
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.avatar.WAVE_GREETING_MS
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One bubble in the chat list. */
data class UiMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false,
)

/** Something the UI must ask the user before the chat can continue. */
sealed interface PendingAction {
    val toolName: String
    val argsJson: String
    val prompt: String

    /**
     * Approval card. Every state-changing tool has requiresConfirmation=true: show [prompt] (Maya asking,
     * e.g. "Want me to set an alarm for 6:00 AM? Tap Allow.") with Allow/Deny, then call
     * [ChatController.respondToConfirmation]. Nothing has happened yet while this is pending.
     */
    data class Confirm(
        override val toolName: String,
        override val argsJson: String,
        override val prompt: String,
    ) : PendingAction

    /** Tool returned needsPermission: request [permission], then call [ChatController.onPermissionResult]. */
    data class Permission(
        override val toolName: String,
        override val argsJson: String,
        val permission: String,
        override val prompt: String,
        /** Permissions already requested for this same call (bounds the re-dispatch chain). */
        val asked: Set<String> = emptySet(),
    ) : PendingAction
}

data class ChatUiState(
    val messages: List<UiMessage> = emptyList(),
    val avatar: AvatarState = AvatarState.IDLE,
    val pending: PendingAction? = null,
    val busy: Boolean = false,
    /** A crisis was mentioned recently: persona flirt lines are suppressed. */
    val supportMode: Boolean = false,
)

/**
 * Chat state machine for the UI: deterministic intent parser first, LLM fallback second, every reply
 * through [ReplySafety], then streamed to the screen.
 *
 * Avatar: WAVE on [greet] (app open), THINKING while a reply is being generated (intent parsing, tool
 * call, LLM), TALKING while the reviewed reply streams into its bubble, then CELEBRATE when a tool
 * returned ok or CONCERNED when a tool failed / a permission was denied (each held for [reactionMs]),
 * and finally [restingState] (IDLE, or SLEEPY at night / after a long pause; see core AvatarMoods).
 *
 * Approvals: a tool with requiresConfirmation never runs until the user taps Allow (or types yes/allow);
 * Deny records "User cancelled", answers gently (no guilt), and shows CONCERNED briefly. Maya never
 * claims an action happened unless that tool's [ToolResult] came back ok=true in the same turn: success
 * lines are only picked from an ok result, and any other draft (LLM text included) that reads like a
 * completed action ("I've set your alarm") is replaced by [PersonaLines.notDoneYet] (see [ActionClaims]).
 *
 * Safety: the draft is reviewed with the current user turn; a recent-turns window can only escalate to
 * Refuse/Support (strongest verdict wins). Support keeps [ChatUiState.supportMode] on for
 * [supportTurns] user turns, which turns off the flirty persona pool.
 */
class ChatController(
    private val tools: ToolRegistry,
    private val backend: LlmBackend = EchoLlmBackend(),
    private val safety: ReplySafety = KeywordReplySafety(),
    private val parser: IntentParser = IntentParser(),
    private val lines: PersonaLines = PersonaLines(),
    systemPrompt: String = Persona.systemPrompt,
    private val streamChunkDelayMs: Long = 25,
    private val reactionMs: Long = 1_500,
    /** Where the avatar settles when nothing is happening; the app passes core's restingState(...). */
    private val restingState: () -> AvatarState = { AvatarState.IDLE },
    private val supportTurns: Int = 6,
    private val onAvatarChange: (AvatarState) -> Unit = {},
) : ChatEngine {
    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private val messages = mutableListOf(ChatMessage(ChatMessage.Role.SYSTEM, systemPrompt))
    override val history: List<ChatMessage> get() = synchronized(messages) { messages.toList() }

    private val recentUserTurns = ArrayDeque<String>()
    private var supportLeft = 0
    private var variant = 0
    private var nextId = 1L
    private val lock = Mutex()

    private enum class Outcome { NONE, TOOL_OK, TOOL_FAILED, DECLINED }

    private data class Draft(
        val text: String,
        val outcome: Outcome = Outcome.NONE,
    )

    // ---- public API ----------------------------------------------------------------------------

    /** App opened: WAVE for [greetMs], then settle into [restingState]. */
    suspend fun greet(greetMs: Long = WAVE_GREETING_MS) {
        setAvatar(AvatarState.WAVE)
        delay(greetMs)
        if (!_state.value.busy) setAvatar(restingState())
    }

    /** Re-evaluate the resting pose (e.g. IDLE -> SLEEPY after a long pause); no-op while a turn is running. */
    fun refreshResting() {
        val s = _state.value
        val reacting = s.avatar == AvatarState.CELEBRATE || s.avatar == AvatarState.CONCERNED || s.avatar == AvatarState.WAVE
        if (!s.busy && !reacting) setAvatar(restingState())
    }

    /** Swap the persona prompt (e.g. after the user renames her); history is kept. */
    fun updateSystemPrompt(prompt: String) =
        synchronized(messages) {
            messages[0] = ChatMessage(ChatMessage.Role.SYSTEM, prompt)
        }

    /** Handle one typed message; returns the final (safety-reviewed) reply text. */
    override suspend fun send(userText: String): String =
        lock.withLock {
            val text = userText.trim()
            if (text.isEmpty()) return@withLock ""
            addBubble(fromUser = true, text = text)
            record(ChatMessage(ChatMessage.Role.USER, text))
            rememberTurn(text)

            // A typed yes/no answers a pending confirmation; anything else cancels it.
            val pending = _state.value.pending
            if (pending is PendingAction.Confirm) {
                yesNo(text)?.let { yes -> return@withLock runTurn(text) { confirmInternal(pending, yes) } }
                setPending(null)
            } else if (pending != null) {
                setPending(null)
            }

            runTurn(text) { draftFor(text) }
        }

    /** User tapped Allow ([accept]=true) or Deny on a [PendingAction.Confirm] approval card. */
    suspend fun respondToConfirmation(accept: Boolean): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Confirm ?: return@withLock ""
            runTurn("") { confirmInternal(p, accept) }
        }

    /**
     * The user answered an Android permission prompt raised by [PendingAction.Permission].
     *
     * Granted: the pending call is re-dispatched automatically. This needs no second approval, because the
     * Permission card only ever appears after the call already passed the approval gate (Allow, or a tool
     * without requiresConfirmation). If the retry asks for another permission it hasn't asked for yet
     * (set_reminder: notifications, then exact alarms), that is requested next, up to [MAX_PERMISSION_STEPS].
     *
     * Denied: nothing runs ("Permission denied", CONCERNED, no success claim).
     */
    suspend fun onPermissionResult(granted: Boolean): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Permission ?: return@withLock ""
            setPending(null)
            runTurn("") {
                if (!granted) {
                    record(toolMessage(p.toolName, ToolResult.failure("Permission denied")))
                    Draft(lines.permissionDenied(), Outcome.TOOL_FAILED)
                } else {
                    val r = dispatch(p.toolName, p.argsJson)
                    val asked = p.asked + p.permission
                    val next = r.needsPermission
                    when {
                        r.ok -> Draft(lines.success(p.toolName, p.argsJson, variant, flirty()), Outcome.TOOL_OK)
                        next != null && next !in asked && asked.size < MAX_PERMISSION_STEPS -> {
                            val prompt = lines.permissionPrompt(next)
                            setPending(PendingAction.Permission(p.toolName, p.argsJson, next, prompt, asked))
                            Draft(prompt, Outcome.NONE)
                        }
                        else -> Draft(lines.failure(p.toolName, r.message, variant), Outcome.TOOL_FAILED)
                    }
                }
            }
        }

    // ---- turn pipeline -------------------------------------------------------------------------

    private suspend fun runTurn(
        userText: String,
        produce: suspend () -> Draft,
    ): String {
        busy(true)
        setAvatar(AvatarState.THINKING)
        val final: String
        val reaction: AvatarState?
        try {
            // A crisis turn gets the Support reply; don't run tools or the LLM for it.
            val crisisNow = userText.isNotEmpty() && updateSupportMode(userText)
            val produced =
                if (crisisNow) {
                    Draft("")
                } else {
                    try {
                        produce()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Draft("Sorry, my brain hiccuped there. Could you say that again?")
                    }
                }
            // Only an ok ToolResult from this turn may back a "done" line.
            val draft =
                if (produced.outcome != Outcome.TOOL_OK && ActionClaims.claimsDone(produced.text)) {
                    Draft(lines.notDoneYet(variant), produced.outcome)
                } else {
                    produced
                }
            val verdict = review(userText, draft.text)
            final = KeywordReplySafety.replacementOf(verdict) ?: draft.text
            reaction =
                when {
                    verdict != SafetyVerdict.Allow -> null // a safety replacement never celebrates or frets
                    draft.outcome == Outcome.TOOL_OK -> AvatarState.CELEBRATE
                    draft.outcome == Outcome.TOOL_FAILED || draft.outcome == Outcome.DECLINED -> AvatarState.CONCERNED
                    else -> null
                }
            record(ChatMessage(ChatMessage.Role.ASSISTANT, final))
            stream(final)
        } finally {
            busy(false)
        }
        if (reaction != null) {
            setAvatar(reaction)
            delay(reactionMs)
        }
        setAvatar(restingState())
        return final
    }

    private suspend fun draftFor(text: String): Draft =
        when (val intent = parser.parse(text)) {
            is Intent.Tool -> runTool(intent.toolName, intent.argsJson)
            is Intent.NeedsDetail -> Draft(lines.askFor(intent.toolName, intent.missing))
            Intent.Unrecognised -> llmDraft()
        }

    private suspend fun llmDraft(): Draft {
        val all = tools.all()
        val reply = backend.complete(history, if (all.isEmpty()) null else ToolCallParser.toolsJson(all))
        val call = reply.toolCalls.firstOrNull { tools.get(it.name) != null }
        if (call != null) {
            record(
                ChatMessage(
                    ChatMessage.Role.ASSISTANT,
                    "<tool_call>\n{\"name\": ${MiniJson.quote(call.name)}, \"arguments\": ${call.argsJson}}\n</tool_call>",
                ),
            )
            // The model's own prose about the call ("Done! I've added...") is never shown: the user only
            // sees the approval prompt, then a success line if and only if the ToolResult is ok.
            return runTool(call.name, call.argsJson)
        }
        if (reply.toolCalls.isNotEmpty()) {
            // It tried a tool but the call was malformed or named a tool we don't have: nothing ran.
            val bad = reply.toolCalls.first()
            val why = if (bad.name == ToolCallParser.INVALID_CALL) "Malformed tool call" else "Unknown tool: ${bad.name}"
            record(toolMessage(bad.name, ToolResult.failure(why)))
            return Draft(lines.toolCallFailed(variant), Outcome.TOOL_FAILED)
        }
        return Draft(reply.text.ifBlank { "Hmm, I lost my train of thought. Say that again?" })
    }

    private suspend fun runTool(
        name: String,
        argsJson: String,
    ): Draft {
        val tool = tools.get(name)
        if (tool != null && tool.requiresConfirmation) {
            val prompt = lines.confirmPrompt(name, argsJson)
            setPending(PendingAction.Confirm(name, argsJson, prompt))
            return Draft(prompt)
        }
        return fromResult(name, argsJson, dispatch(name, argsJson))
    }

    private suspend fun confirmInternal(
        p: PendingAction.Confirm,
        yes: Boolean,
    ): Draft {
        setPending(null)
        if (!yes) {
            record(toolMessage(p.toolName, ToolResult.failure("User cancelled")))
            return Draft(lines.cancelled(variant), Outcome.DECLINED)
        }
        return fromResult(p.toolName, p.argsJson, dispatch(p.toolName, p.argsJson))
    }

    private fun fromResult(
        name: String,
        argsJson: String,
        r: ToolResult,
    ): Draft =
        when {
            r.ok -> Draft(lines.success(name, argsJson, variant, flirty()), Outcome.TOOL_OK)
            r.needsPermission != null -> {
                val prompt = lines.permissionPrompt(r.needsPermission!!)
                setPending(PendingAction.Permission(name, argsJson, r.needsPermission!!, prompt))
                Draft(prompt)
            }
            else -> Draft(lines.failure(name, r.message, variant), Outcome.TOOL_FAILED)
        }

    private suspend fun dispatch(
        name: String,
        argsJson: String,
    ): ToolResult {
        val r =
            try {
                tools.dispatch(name, argsJson)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ToolResult.failure("Tool error: ${e.javaClass.simpleName}") // dispatch errors are failures, not hiccups
            }
        record(toolMessage(name, r))
        return r
    }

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

    private fun flirty() = supportLeft == 0

    private fun review(
        userText: String,
        draft: String,
    ): SafetyVerdict {
        val current = safety.review(userText, draft)
        if (recentUserTurns.size < 2) return current
        // Escalation across turns: the joined window may only upgrade to Refuse (e.g. "I'm 14." >> "be my gf?").
        // Support from earlier turns is handled by supportMode (no flirting) without replacing later replies.
        val window = safety.review(recentUserTurns.joinToString("\n"), draft)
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

    private suspend fun stream(text: String) {
        setAvatar(AvatarState.TALKING)
        val id = addBubble(fromUser = false, text = "", streaming = true)
        val words = Regex("\\S+\\s*").findAll(text).map { it.value }.toList()
        val sb = StringBuilder()
        for (w in words) {
            sb.append(w)
            updateBubble(id, sb.toString(), streaming = true)
            if (streamChunkDelayMs > 0) delay(streamChunkDelayMs)
        }
        updateBubble(id, text, streaming = false)
        variant++
    }

    private fun setAvatar(a: AvatarState) {
        if (_state.value.avatar != a) {
            _state.update { it.copy(avatar = a) }
            onAvatarChange(a)
        }
    }

    private fun busy(b: Boolean) = _state.update { it.copy(busy = b) }

    private fun setPending(p: PendingAction?) = _state.update { it.copy(pending = p) }

    private fun addBubble(
        fromUser: Boolean,
        text: String,
        streaming: Boolean = false,
    ): Long {
        val id = nextId++
        _state.update { it.copy(messages = it.messages + UiMessage(id, fromUser, text, streaming)) }
        return id
    }

    private fun updateBubble(
        id: Long,
        text: String,
        streaming: Boolean,
    ) = _state.update { s -> s.copy(messages = s.messages.map { if (it.id == id) it.copy(text = text, streaming = streaming) else it }) }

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
        /** At most this many permission prompts for one call (set_reminder needs two at most). */
        const val MAX_PERMISSION_STEPS = 3

        private val yes =
            Regex(
                "^(y|yes|yeah|yep|yup|sure|ok|okay|allow|do it|go ahead|please do|confirm|sounds good|yes please)[.! ]*$",
                RegexOption.IGNORE_CASE,
            )
        private val no =
            Regex("^(n|no|nope|nah|deny|cancel|don't|dont|stop|never ?mind|no thanks|no thank you)[.! ]*$", RegexOption.IGNORE_CASE)

        fun yesNo(t: String): Boolean? =
            when {
                yes.matches(t.trim()) -> true
                no.matches(t.trim()) -> false
                else -> null
            }
    }
}
