package com.kokannadian.companion.core.tools

import kotlinx.coroutines.CancellationException
import java.util.UUID

/**
 * Thread-safe registry the chat engine uses to list and dispatch tools by name.
 *
 * Approval gate: a tool with [CompanionTool.requiresConfirmation] never runs from [dispatch] unless the caller passes a
 * matching, unexpired, unused [Approval] (minted by [approve] after the user tapped Allow / said "yes" on the card),
 * or the user turned on "don't ask again" for it ([setAutoApprove], refused for [ToolNames.NEVER_AUTO_APPROVE] and
 * for tools with allowsAutoApprove=false). Without one, dispatch returns ok=false with [ToolResult.approvalRequest].
 * Before the card is created the tool may bind the call to what it refers to now ([CompanionTool.bindForApproval]);
 * the approved run then uses those bound args. An approved call that stops at an Android permission may be approved
 * once more (same request, identical args, inside the original 2-minute window) after the grant.
 *
 * @param clock monotonic millis for approval expiry (default [MonotonicClock.now]; the app passes
 *   `SystemClock::elapsedRealtime`), so changing the phone's time can't stretch or cut the 2-minute window. Must be the
 *   same clock source as the ChatController's. Injectable for tests.
 */
class ToolRegistry(
    tools: Iterable<CompanionTool> = emptyList(),
    private val clock: () -> Long = MonotonicClock::now,
    private val autoApprove: AutoApproveStore = InMemoryAutoApproveStore(),
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val tools = LinkedHashMap<String, CompanionTool>()

    /**
     * @param callerArgs the args the caller originally dispatched with. When the tool bound the call to something more
     *   specific ([CompanionTool.bindForApproval]), the caller may redeem with either these or [ApprovalRequest.argsJson];
     *   only the bound args ever run.
     */
    private class Pending(
        val request: ApprovalRequest,
        val callerArgs: String = request.argsJson,
        /** Already re-armed once after a permission stop; a second stop doesn't re-arm again. */
        val rearmed: Boolean = false,
        var nonce: Long? = null,
    )

    private val pending = LinkedHashMap<String, Pending>()
    private var nextNonce = 1L

    init {
        tools.forEach(::register)
    }

    @Synchronized
    fun register(tool: CompanionTool) {
        require(tool.name.matches(Regex("[a-z][a-z0-9_]*"))) { "Tool name must be snake_case: ${tool.name}" }
        require(tool.name !in tools) { "Duplicate tool: ${tool.name}" }
        tools[tool.name] = tool
    }

    @Synchronized
    fun get(name: String): CompanionTool? = tools[name]

    @Synchronized
    fun all(): List<CompanionTool> = tools.values.toList()

    // ---- approvals -----------------------------------------------------------------------------

    /** The user explicitly approved [requestId] on its card. Null if it is unknown, already used or denied. */
    @Synchronized
    fun approve(requestId: String): Approval? {
        val p = pending[requestId] ?: return null
        val nonce = nextNonce++
        p.nonce = nonce // re-approving replaces any earlier, unredeemed Approval for the same card
        return Approval(p.request.id, p.request.tool, p.request.argsJson, nonce)
    }

    /** The user tapped Not now (deny), dismissed the card or it timed out. @return whether it was still pending. */
    @Synchronized
    fun deny(requestId: String): Boolean = pending.remove(requestId) != null

    /** Whether "don't ask again" may be offered for [name] at all. */
    @Synchronized
    fun canAutoApprove(name: String): Boolean {
        val tool = tools[name] ?: return false
        return tool.requiresConfirmation && tool.allowsAutoApprove && name !in ToolNames.NEVER_AUTO_APPROVE
    }

    @Synchronized
    fun isAutoApproved(name: String): Boolean = canAutoApprove(name) && name in autoApprove.enabled()

    /**
     * Turn "don't ask again" on or off for one tool. Turning it off always works (revocable in settings).
     * @return false (and nothing stored) if [enabled] is true but the tool may never be auto-approved.
     */
    @Synchronized
    fun setAutoApprove(
        name: String,
        enabled: Boolean,
    ): Boolean {
        if (enabled && !canAutoApprove(name)) return false
        autoApprove.set(name, enabled)
        return true
    }

    // ---- dispatch ------------------------------------------------------------------------------

    /**
     * Calls the tool if allowed; unknown names and exceptions become ok=false results (never throws, except
     * cancellation). See the class doc for the approval rules.
     */
    suspend fun dispatch(
        name: String,
        argsJson: String,
        approval: Approval? = null,
    ): ToolResult {
        val tool = get(name) ?: return ToolResult.failure("Unknown tool: $name")
        if (!tool.requiresConfirmation) return run(tool, argsJson)
        if (approval == null) {
            val bound = bind(tool, argsJson)
            if (bound is ApprovalBinding.Reject) return bound.result.copy(ok = false, approvalRequest = null)
            val boundArgs = (bound as ApprovalBinding.Bind).argsJson
            return gateWithoutApproval(tool, boundArgs, callerArgs = argsJson) ?: run(tool, argsJson)
        }
        val redeemed =
            when (val r = redeem(approval, name, argsJson)) {
                is Redeemed.Refused -> return r.result
                is Redeemed.Ok -> r.pending
            }
        val result = run(tool, redeemed.request.argsJson) // always the bound args the user saw on the card
        if (result.needsPermission != null) rearm(redeemed)
        return result
    }

    private fun bind(
        tool: CompanionTool,
        argsJson: String,
    ): ApprovalBinding =
        try {
            tool.bindForApproval(argsJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ApprovalBinding.Bind(argsJson)
        }

    private sealed interface Redeemed {
        class Ok(
            val pending: Pending,
        ) : Redeemed

        class Refused(
            val result: ToolResult,
        ) : Redeemed
    }

    /** Null = may run (auto-approved). Otherwise the needs-approval result. */
    @Synchronized
    private fun gateWithoutApproval(
        tool: CompanionTool,
        argsJson: String,
        callerArgs: String,
    ): ToolResult? {
        if (isAutoApproved(tool.name)) return null
        val now = clock()
        pending.values.removeAll { it.request.isExpired(now) }
        val summary =
            try {
                tool.approvalSummary(argsJson).trim().ifEmpty { "use ${tool.name}" }
            } catch (e: Exception) {
                "use ${tool.name}"
            }
        val request = ApprovalRequest(newId(), tool.name, argsJson, summary, now, now + ApprovalRequest.TTL_MILLIS)
        pending[request.id] = Pending(request, callerArgs)
        return ToolResult(
            ok = false,
            message = "Waiting for your OK to $summary.",
            data = errorJson(ApprovalErrors.NEEDS_APPROVAL, "request_id" to request.id, "summary" to summary),
            approvalRequest = request,
        )
    }

    /** Ok = the approval is valid and now spent. Otherwise why it was refused (the request is gone either way). */
    @Synchronized
    private fun redeem(
        approval: Approval,
        name: String,
        argsJson: String,
    ): Redeemed {
        val p = pending[approval.requestId]
        if (p == null || p.nonce == null || p.nonce != approval.nonce) {
            return Redeemed.Refused(refusal(ApprovalErrors.INVALID, "That approval was already used or cancelled, so I didn't do it."))
        }
        pending.remove(approval.requestId) // single use, whatever happens next
        val r = p.request
        val sameArgs = argsJson == r.argsJson || argsJson == p.callerArgs
        if (approval.tool != name || r.tool != name || approval.argsJson != r.argsJson || !sameArgs) {
            return Redeemed.Refused(refusal(ApprovalErrors.MISMATCH, "That approval was for something else, so I didn't do it."))
        }
        if (r.isExpired(clock())) {
            return Redeemed.Refused(
                refusal(
                    ApprovalErrors.EXPIRED,
                    "I waited 2 minutes without an answer, so I didn't ${r.summary}. Ask me again if you still want it.",
                ),
            )
        }
        return Redeemed.Ok(p)
    }

    /**
     * The approved call stopped at an Android permission prompt: keep the same request (same id, same exact args, and
     * the *original* 2-minute window, not a fresh one) pending so the caller can [approve] it once more after the grant
     * without a second card. Lead decision: one retry, identical args, inside the original window. The spent [Approval]
     * stays spent; a request whose window already closed is not re-armed.
     */
    @Synchronized
    private fun rearm(spent: Pending) {
        if (spent.rearmed || spent.request.isExpired(clock())) return
        pending[spent.request.id] = Pending(spent.request, spent.callerArgs, rearmed = true)
    }

    private suspend fun run(
        tool: CompanionTool,
        argsJson: String,
    ): ToolResult =
        try {
            tool.invoke(argsJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ToolResult.failure("Tool ${tool.name} failed: ${e.message ?: e::class.simpleName}")
        }

    private fun refusal(
        code: String,
        message: String,
    ) = ToolResult(ok = false, message = message, data = errorJson(code))

    private fun errorJson(
        code: String,
        vararg extra: Pair<String, String>,
    ): String = (listOf("error" to code) + extra).joinToString(",", "{", "}") { (k, v) -> "${quote(k)}:${quote(v)}" }

    private fun quote(s: String): String =
        buildString {
            append('"')
            for (c in s) {
                when {
                    c == '"' -> append("\\\"")
                    c == '\\' -> append("\\\\")
                    c < ' ' -> append("\\u%04x".format(c.code))
                    else -> append(c)
                }
            }
            append('"')
        }
}
