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
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.tools.Approval
import com.kokannadian.companion.core.tools.ApprovalErrors
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.ToolNames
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
     * The registry refused to run a gated tool without approval: show the approval card ([prompt] /
     * [request].summary, Allow / Deny), then call [ChatController.respondToConfirmation]. A typed or spoken "yes"
     * counts only while this card is pending. After [ApprovalRequest.expiresAtMillis] it counts as denied
     * (call [ChatController.expirePendingIfStale] when the timer runs out).
     */
    data class Confirm(
        override val toolName: String,
        override val argsJson: String,
        override val prompt: String,
        val request: ApprovalRequest? = null,
    ) : PendingAction

    /** Tool returned needsPermission: request [permission], then call [ChatController.onPermissionResult]. */
    data class Permission(
        override val toolName: String,
        override val argsJson: String,
        val permission: String,
        override val prompt: String,
        /** Set when the user already approved this call; the retry after the grant reuses that approval. */
        val request: ApprovalRequest? = null,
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
 * Avatar: THINKING while a reply is being generated (intent parsing, tool call, LLM), TALKING while the
 * reviewed reply streams into its bubble, CELEBRATE when a tool returned ok (held for [celebrateMs]),
 * otherwise back to IDLE.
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
    private val celebrateMs: Long = 1_500,
    private val supportTurns: Int = 6,
    private val onAvatarChange: (AvatarState) -> Unit = {},
    /** Epoch millis, for approval-card expiry. Injectable for tests. */
    private val clock: () -> Long = System::currentTimeMillis,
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

    private data class Draft(
        val text: String,
        val toolOk: Boolean = false,
    )

    // ---- public API ----------------------------------------------------------------------------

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
                dismiss(pending)
            } else if (pending != null) {
                dismiss(pending)
            }

            runTurn(text) { draftFor(text) }
        }

    /** User tapped Yes/No on a [PendingAction.Confirm]. */
    suspend fun respondToConfirmation(accept: Boolean): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Confirm ?: return@withLock ""
            runTurn("") { confirmInternal(p, accept) }
        }

    /**
     * Call when the pending card's [ApprovalRequest.expiresAtMillis] has passed (e.g. from a UI timer): the card is
     * removed, counts as denied, and Maya says so. Returns "" if there is nothing (yet) to expire.
     */
    suspend fun expirePendingIfStale(): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Confirm ?: return@withLock ""
            val req = p.request ?: return@withLock ""
            if (!req.isExpired(clock())) return@withLock ""
            runTurn("") { expired(p, req) }
        }

    /** Result of the Android permission request for a [PendingAction.Permission]; retries the tool once if granted. */
    suspend fun onPermissionResult(granted: Boolean): String =
        lock.withLock {
            val p = _state.value.pending as? PendingAction.Permission ?: return@withLock ""
            setPending(null)
            runTurn("") {
                if (!granted) {
                    p.request?.let { tools.deny(it.id) }
                    record(toolMessage(p.toolName, ToolResult.failure("Permission denied")))
                    Draft(lines.permissionDenied())
                } else {
                    // The user's Allow on the card still covers this one retry (same request, same exact args).
                    val r = dispatch(p.toolName, p.argsJson, p.request?.let { tools.approve(it.id) })
                    p.request?.let { tools.deny(it.id) } // never leave it re-armable after the retry
                    when {
                        r.ok -> okDraft(p.toolName, p.argsJson, r)
                        errorOf(r) == ApprovalErrors.EXPIRED -> Draft(lines.approvalExpired(p.request?.summary))
                        else -> Draft(lines.failure(p.toolName, r.message, variant)) // no second permission loop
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
        val ok: Boolean
        try {
            // A crisis turn gets the Support reply; don't run tools or the LLM for it.
            val crisisNow = userText.isNotEmpty() && updateSupportMode(userText)
            val draft =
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
            val verdict = review(userText, draft.text)
            final = KeywordReplySafety.replacementOf(verdict) ?: draft.text
            ok = draft.toolOk && verdict == SafetyVerdict.Allow
            record(ChatMessage(ChatMessage.Role.ASSISTANT, final))
            stream(final)
        } finally {
            busy(false)
        }
        if (ok) {
            setAvatar(AvatarState.CELEBRATE)
            delay(celebrateMs)
        }
        setAvatar(AvatarState.IDLE)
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
            return runTool(call.name, call.argsJson)
        }
        return Draft(reply.text.ifBlank { "Hmm, I lost my train of thought. Say that again?" })
    }

    private suspend fun runTool(
        name: String,
        argsJson: String,
    ): Draft {
        // The registry decides: read-only (or "don't ask again") tools run now; gated ones come back with a request.
        val r = tools.dispatch(name, argsJson)
        val req = r.approvalRequest
        if (req != null) {
            val prompt = lines.confirmPrompt(name, argsJson, req.summary)
            setPending(PendingAction.Confirm(name, argsJson, prompt, req))
            return Draft(prompt)
        }
        record(toolMessage(name, r))
        return fromResult(name, argsJson, r, request = null)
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
            return Draft(lines.cancelled(variant))
        }
        if (req != null && req.isExpired(clock())) return expired(p, req)
        val r = dispatch(p.toolName, p.argsJson, req?.let { tools.approve(it.id) })
        if (errorOf(r) == ApprovalErrors.EXPIRED) return Draft(lines.approvalExpired(req?.summary))
        return fromResult(p.toolName, p.argsJson, r, req)
    }

    /** An unanswered card past its 2 minutes: counts as denied, and Maya says so. */
    private fun expired(
        p: PendingAction.Confirm,
        req: ApprovalRequest,
    ): Draft {
        setPending(null)
        tools.deny(req.id)
        record(toolMessage(p.toolName, ToolResult.failure("Approval expired after 2 minutes; nothing was done")))
        return Draft(lines.approvalExpired(req.summary))
    }

    /** Typing something else while a card is shown dismisses it: that request can never be approved later. */
    private fun dismiss(p: PendingAction) {
        when (p) {
            is PendingAction.Confirm -> p.request
            is PendingAction.Permission -> p.request
        }?.let { tools.deny(it.id) }
        setPending(null)
    }

    private fun fromResult(
        name: String,
        argsJson: String,
        r: ToolResult,
        request: ApprovalRequest?,
    ): Draft =
        when {
            r.ok -> okDraft(name, argsJson, r)
            r.needsPermission != null -> {
                val prompt = lines.permissionPrompt(r.needsPermission!!)
                setPending(PendingAction.Permission(name, argsJson, r.needsPermission!!, prompt, request))
                Draft(prompt)
            }
            else -> Draft(lines.failure(name, r.message, variant))
        }

    /** List/cancel tools report exactly what they found or removed, so Maya reads their message back. */
    private fun okDraft(
        name: String,
        argsJson: String,
        r: ToolResult,
    ): Draft =
        if (name in RESULT_TEXT_TOOLS) {
            Draft(r.message, toolOk = true)
        } else {
            Draft(lines.success(name, argsJson, variant, flirty()), toolOk = true)
        }

    private suspend fun dispatch(
        name: String,
        argsJson: String,
        approval: Approval? = null,
    ): ToolResult {
        val r = tools.dispatch(name, argsJson, approval)
        record(toolMessage(name, r))
        return r
    }

    private fun errorOf(r: ToolResult): String? =
        r.data?.let { MiniJson.parseObject(it)?.get("error") as? String }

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
        private val RESULT_TEXT_TOOLS = setOf(ToolNames.LIST_NOTES, ToolNames.LIST_REMINDERS, ToolNames.CANCEL_REMINDER)

        private val yes =
            Regex(
                "^(y|yes|yeah|yep|yup|sure|ok|okay|do it|go ahead|please do|confirm|sounds good|yes please)[.! ]*$",
                RegexOption.IGNORE_CASE,
            )
        private val no = Regex("^(n|no|nope|nah|cancel|don't|dont|stop|never ?mind|no thanks|no thank you)[.! ]*$", RegexOption.IGNORE_CASE)

        fun yesNo(t: String): Boolean? =
            when {
                yes.matches(t.trim()) -> true
                no.matches(t.trim()) -> false
                else -> null
            }
    }
}
