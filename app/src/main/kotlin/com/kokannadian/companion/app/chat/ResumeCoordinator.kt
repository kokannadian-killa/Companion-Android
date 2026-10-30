package com.kokannadian.companion.app.chat

import androidx.annotation.VisibleForTesting
import com.kokannadian.companion.actions.ResumeOffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one place that decides when Maya offers to finish a request get_app interrupted (docs/actions-spec.md get_app,
 * OVERLAY-ACTIONS §3.3), whichever surface noticed the app is back in front:
 *
 * - **A chat screen is in front** (MainActivity / ChatActivity onResume, or ProcessLifecycleOwner ON_START with one
 *   started): a **new** approval card right away ([showCard] = ChatController.offerResume, which uses
 *   ToolRegistry.requestApproval), then the remembered entry is cleared.
 * - **Only the home-screen overlay is showing** (it came back visible, the app process came to the foreground, or a
 *   package was added): no card yet. [hint] is set, so the overlay goes to ASKING with "{App} is installed. Want me to
 *   finish what you asked?". Tapping Maya or the bubble calls [accept], which asks for that fresh card and the overlay
 *   then opens the chat with it showing. A hint never runs anything.
 *
 * Never while a card is pending or a reply is streaming ([busy]). Deduped: only one check runs at a time, each entry
 * is hinted at most once, and the card clears the entry, so chat + overlay both noticing shows one offer. The entry
 * itself still goes on deny (cleared when its card was shown) and on its 30-minute expiry ([ready] drops it).
 * Main thread only (the session scope).
 */
class ResumeCoordinator(
    private val ready: suspend () -> ResumeOffer?,
    /** Forget the offer that was just shown, only if it is still the remembered one (a newer request is kept). */
    private val clear: suspend (ResumeOffer) -> Unit,
    private val showCard: suspend (ResumeOffer) -> Boolean,
    private val busy: () -> Boolean,
    private val chatVisible: () -> Boolean,
    private val overlayVisible: () -> Boolean,
) {
    /** What the overlay shows while only it can see the user; null = nothing to offer there. */
    data class Hint(
        val appName: String,
        val key: Long,
    )

    enum class Result { NONE, BUSY, CARD, HINT }

    private val _hint = MutableStateFlow<Hint?>(null)
    val hint: StateFlow<Hint?> = _hint.asStateFlow()

    private var checking = false
    private var hintedKey: Long? = null

    /** Any trigger: decide card (chat in front), hint (overlay only) or nothing. */
    suspend fun check(): Result {
        if (checking) return Result.NONE
        checking = true
        try {
            if (busy()) return Result.BUSY
            val offer = ready()
            if (offer == null) {
                _hint.value = null // expired or not installed (yet)
                return Result.NONE
            }
            if (chatVisible()) return if (card(offer)) Result.CARD else Result.NONE
            if (!overlayVisible()) return Result.NONE
            if (hintedKey == offer.savedAtEpochMillis) return Result.NONE // already offered on the overlay
            hintedKey = offer.savedAtEpochMillis
            _hint.value = Hint(offer.appName, offer.savedAtEpochMillis)
            return Result.HINT
        } finally {
            checking = false
        }
    }

    /**
     * The user tapped Maya or the hint bubble: ask for the fresh approval card (never run anything here). True if the
     * card is now pending, so the caller opens the chat to show it. False if there was no hint, the entry expired, or a
     * card / reply was already in progress (the chat then shows that one).
     */
    suspend fun accept(): Boolean {
        _hint.value ?: return false
        _hint.value = null
        if (checking || busy()) return false
        checking = true
        try {
            val offer = ready() ?: return false
            return card(offer)
        } finally {
            checking = false
        }
    }

    /**
     * Robolectric only: forget an in-flight check. The process-wide ChatSession outlives each test's main looper, and
     * a check suspended on the IO hop when a test ends is never resumed, which would leave [checking] stuck.
     */
    @VisibleForTesting
    fun resetForTests() {
        checking = false
        hintedKey = null
        _hint.value = null
    }

    /** The hint bubble timed out, a card came up, or the overlay went away: stop asking there (the entry stays). */
    fun dismissHint() {
        _hint.value = null
    }

    private suspend fun card(offer: ResumeOffer): Boolean {
        if (!showCard(offer)) return false
        clear(offer)
        _hint.value = null
        return true
    }
}
