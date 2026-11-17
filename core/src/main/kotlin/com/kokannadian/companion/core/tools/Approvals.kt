package com.kokannadian.companion.core.tools

/**
 * A state-changing tool call waiting for the user's explicit Allow. Returned in [ToolResult.approvalRequest]
 * by [ToolRegistry.dispatch]; the UI shows [summary] on a card ("Maya wants to: set a reminder for 6 PM").
 *
 * @param argsJson the exact args that will run if approved (byte-for-byte; nothing is re-parsed or merged).
 * @param createdAtMillis on the registry's monotonic clock ([MonotonicClock] / elapsedRealtime), **not** epoch time.
 * @param expiresAtMillis same clock; compare only with that clock (e.g. the ChatController's expiry timer).
 * @param display optional typed, localisable form of [summary] ([CompanionTool.approvalDisplay]) for the card. Never
 *   sent to the model; null = show [summary].
 */
data class ApprovalRequest(
    val id: String,
    val tool: String,
    val argsJson: String,
    val summary: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val display: DisplayText? = null,
) {
    fun isExpired(nowMillis: Long): Boolean = nowMillis >= expiresAtMillis

    companion object {
        /** Lead decision 3: an unanswered card expires after 2 minutes and counts as denied. */
        const val TTL_MILLIS: Long = 2 * 60 * 1000L
    }
}

/**
 * Proof the user approved one [ApprovalRequest]. Only [ToolRegistry.approve] can mint one (internal constructor),
 * it is bound to the request id, tool and exact args, and the registry accepts it at most once.
 */
class Approval internal constructor(
    val requestId: String,
    val tool: String,
    val argsJson: String,
    internal val nonce: Long,
) {
    override fun toString() = "Approval(requestId=$requestId, tool=$tool)"
}

/** What [CompanionTool.bindForApproval] decided before an approval card is created. */
sealed interface ApprovalBinding {
    /** Ask for approval of exactly [argsJson] (may differ from the args the caller passed). */
    data class Bind(
        val argsJson: String,
    ) : ApprovalBinding

    /** Don't ask: return [result] (must be ok=false; nothing ran). */
    data class Reject(
        val result: ToolResult,
    ) : ApprovalBinding
}

/**
 * Where the per-tool "don't ask again" choices live; settings can revoke them. For now the app uses
 * [InMemoryAutoApproveStore] only: choices are kept **in memory only** and reset when the app process restarts.
 * No persistence yet.
 */
interface AutoApproveStore {
    fun enabled(): Set<String>

    fun set(
        tool: String,
        enabled: Boolean,
    )
}

/** In memory only: "don't ask again" choices reset when the app restarts. */
class InMemoryAutoApproveStore : AutoApproveStore {
    private val tools = mutableSetOf<String>()

    @Synchronized override fun enabled(): Set<String> = tools.toSet()

    @Synchronized override fun set(
        tool: String,
        enabled: Boolean,
    ) {
        if (enabled) tools += tool else tools -= tool
    }
}

/** Machine-readable error codes in ToolResult.data for approval outcomes (`{"error": code}`). */
object ApprovalErrors {
    const val NEEDS_APPROVAL = "needs_approval"
    const val EXPIRED = "approval_expired"
    const val INVALID = "approval_invalid"
    const val MISMATCH = "approval_mismatch"
}
