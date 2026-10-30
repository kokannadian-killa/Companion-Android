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
 *
 * @param clock epoch millis; injectable for tests.
 */
class ToolRegistry(
    tools: Iterable<CompanionTool> = emptyList(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val autoApprove: AutoApproveStore = InMemoryAutoApproveStore(),
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val tools = LinkedHashMap<String, CompanionTool>()

    private class Pending(
        val request: ApprovalRequest,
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

    /** The user tapped Deny, dismissed the card or it timed out. @return whether it was still pending. */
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
        if (tool.requiresConfirmation) {
            val gate = if (approval == null) gateWithoutApproval(tool, argsJson) else redeem(approval, name, argsJson)
            if (gate != null) return gate
        }
        val result = run(tool, argsJson)
        if (approval != null && result.needsPermission != null) rearm(approval)
        return result
    }

    /** Null = may run (auto-approved). Otherwise the needs-approval result. */
    @Synchronized
    private fun gateWithoutApproval(
        tool: CompanionTool,
        argsJson: String,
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
        pending[request.id] = Pending(request)
        return ToolResult(
            ok = false,
            message = "Waiting for your OK to $summary.",
            data = errorJson(ApprovalErrors.NEEDS_APPROVAL, "request_id" to request.id, "summary" to summary),
            approvalRequest = request,
        )
    }

    /** Null = the approval is valid and now spent. Otherwise why it was refused (the request is gone either way). */
    @Synchronized
    private fun redeem(
        approval: Approval,
        name: String,
        argsJson: String,
    ): ToolResult? {
        val p = pending[approval.requestId]
        if (p == null || p.nonce == null || p.nonce != approval.nonce) {
            return refusal(ApprovalErrors.INVALID, "That approval was already used or cancelled, so I didn't do it.")
        }
        pending.remove(approval.requestId) // single use, whatever happens next
        val r = p.request
        if (approval.tool != name || r.tool != name || approval.argsJson != argsJson || r.argsJson != argsJson) {
            return refusal(ApprovalErrors.MISMATCH, "That approval was for something else, so I didn't do it.")
        }
        if (r.isExpired(clock())) {
            return refusal(
                ApprovalErrors.EXPIRED,
                "I waited 2 minutes without an answer, so I didn't ${r.summary}. Ask me again if you still want it.",
            )
        }
        return null
    }

    /**
     * The approved call stopped at an Android permission prompt: keep the same request (same id, same exact args, a fresh
     * 2-minute window) pending so the caller can [approve] it once more after the grant without a second card. The spent
     * [Approval] stays spent.
     */
    @Synchronized
    private fun rearm(approval: Approval) {
        val t = tools[approval.tool] ?: return
        val req =
            ApprovalRequest(
                approval.requestId,
                t.name,
                approval.argsJson,
                runCatching { t.approvalSummary(approval.argsJson) }.getOrDefault("use ${t.name}"),
                clock(),
                clock() + ApprovalRequest.TTL_MILLIS,
            )
        pending[req.id] = Pending(req)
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
