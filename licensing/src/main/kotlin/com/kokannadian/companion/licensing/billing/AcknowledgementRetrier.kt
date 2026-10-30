package com.kokannadian.companion.licensing.billing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Backoff for [AcknowledgementRetrier]. Waits are `initialDelayMs * 2^n`, capped at [maxDelayMs]. After the first
 * [tightAttempts] waits (the "tight" loop), it keeps trying every [maxDelayMs] until the purchase is acknowledged or gone.
 *
 * Defaults: waits of 1, 2, 4, 8, 16 and 30 s (61 s), plus up to 4 s of [PlayBillingGateway]'s own per-call retries on
 * each of the 7 tries (28 s), so the tight loop ends about 90 s after the failure. That's well inside the 3 minutes
 * after which Play refunds an unacknowledged licence-tester purchase
 * (https://developer.android.com/google/play/billing/test); real purchases have 3 days
 * (https://developer.android.com/google/play/billing/integrate).
 */
data class AckRetryPolicy(
    val initialDelayMs: Long = 1_000,
    val maxDelayMs: Long = 30_000,
    val tightAttempts: Int = 6,
) {
    init {
        require(initialDelayMs > 0 && maxDelayMs >= initialDelayMs && tightAttempts >= 0)
    }

    /** Wait before retry number [retry] (0-based). Past the tight loop it's always [maxDelayMs]. */
    fun delayFor(retry: Int): Long {
        if (retry >= tightAttempts) return maxDelayMs
        var d = initialDelayMs
        repeat(retry) { d = if (d >= maxDelayMs / 2) maxDelayMs else d * 2 }
        return minOf(d, maxDelayMs)
    }

    /** Sum of the tight loop's waits. */
    val tightWaitMs: Long get() = (0 until tightAttempts).sumOf { delayFor(it) }
}

/**
 * Keeps acknowledging a PURCHASED unlock whose acknowledgement failed, while [scope] (the app's licensing scope) lives.
 * - One loop per purchase token: [schedule] for a token that already has a loop only wakes it up ([immediate]).
 * - Each try re-reads the purchase from the store first. It stops when the purchase is acknowledged (then
 *   [onAcknowledged]), PENDING ([OwnershipResult.Pending]), a different purchase, or gone ([onGone], e.g. refunded or
 *   revoked). If the store can't be reached it waits and tries again.
 * - Waits use the scope's dispatcher (`withTimeoutOrNull`), so a test dispatcher's virtual clock drives them, and
 *   cancelling [scope] stops every loop.
 */
class AcknowledgementRetrier(
    private val scope: CoroutineScope,
    private val billing: BillingGateway,
    private val policy: AckRetryPolicy = AckRetryPolicy(),
    private val onAcknowledged: suspend (FullUnlockPurchase) -> Unit,
    private val onGone: suspend () -> Unit,
) {
    private class Loop(
        val wake: Channel<Unit> = Channel(Channel.CONFLATED),
    ) {
        lateinit var job: Job
    }

    private val loops = mutableMapOf<String, Loop>()

    /** Tokens with a running loop (for tests and diagnostics). */
    val activeTokens: Set<String> get() = synchronized(loops) { loops.keys.toSet() }

    /** Tries made by loops so far, all tokens (for tests). */
    @Volatile var attempts = 0
        private set

    /**
     * Starts a loop for [purchase] unless one is running; then it only wakes that loop up if [immediate].
     * [immediate] = false waits first (we just failed); true tries right away (e.g. the store reconnected).
     */
    fun schedule(
        purchase: FullUnlockPurchase,
        immediate: Boolean = false,
    ) {
        if (purchase.acknowledged) return
        synchronized(loops) {
            loops[purchase.token]?.let { existing ->
                if (immediate) existing.wake.trySend(Unit)
                return
            }
            val loop = Loop()
            loops[purchase.token] = loop
            loop.job = scope.launch { run(purchase.token, immediate, loop) }
            loop.job.invokeOnCompletion { synchronized(loops) { if (loops[purchase.token] === loop) loops.remove(purchase.token) } }
        }
    }

    private suspend fun run(
        token: String,
        immediate: Boolean,
        loop: Loop,
    ) {
        var retry = 0
        if (!immediate) waitOrWake(policy.delayFor(retry++), loop)
        while (true) {
            attempts++
            when (tryOnce(token)) {
                Outcome.DONE -> return
                Outcome.AGAIN -> waitOrWake(policy.delayFor(retry++), loop)
            }
        }
    }

    private suspend fun waitOrWake(
        ms: Long,
        loop: Loop,
    ) {
        withTimeoutOrNull(ms) { loop.wake.receive() }
    }

    private enum class Outcome { DONE, AGAIN }

    private suspend fun tryOnce(token: String): Outcome =
        when (val owned = billing.queryFullUnlock()) {
            is OwnershipResult.Owned ->
                when {
                    owned.purchase.token != token -> Outcome.DONE // another purchase: restore handles it
                    owned.purchase.acknowledged -> Outcome.DONE.also { onAcknowledged(owned.purchase) }
                    billing.acknowledge(owned.purchase) is AcknowledgeResult.Acknowledged ->
                        Outcome.DONE.also { onAcknowledged(owned.purchase.copy(acknowledged = true)) }
                    else -> Outcome.AGAIN
                }
            OwnershipResult.Pending -> Outcome.DONE // not PURCHASED any more: nothing to acknowledge
            OwnershipResult.NotOwned -> Outcome.DONE.also { onGone() }
            is OwnershipResult.Failed -> Outcome.AGAIN // store unreachable: keep trying
        }
}
