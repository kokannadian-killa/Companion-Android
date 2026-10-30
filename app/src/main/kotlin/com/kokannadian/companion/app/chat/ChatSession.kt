package com.kokannadian.companion.app.chat

import android.content.Context
import android.os.SystemClock
import com.kokannadian.companion.actions.ActionTools
import com.kokannadian.companion.app.licensing.Licensing
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.app.settings.CompanionSettings
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.EchoLlmBackend
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.core.avatar.restingState
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * The one process-wide chat session: a single [ChatController] (conversation, pending approval card,
 * avatar state) shared by every surface that shows Maya — the chat screen in [com.kokannadian.companion.app.MainActivity],
 * the overlay route [ChatActivity], and the walking home-screen overlay
 * ([com.kokannadian.companion.app.overlay.OverlayService], which observes [tools] for pending approvals and opens
 * MainActivity on tap). Turns run in [scope], so a reply or approval in flight keeps
 * going if the chat screen closes.
 *
 * Tools: the real Actions tools via `ToolRegistry(ActionTools.all(app))`; the registry owns approvals.
 * Backend is still [EchoLlmBackend] until the model download / native engine UI lands.
 */
class ChatSession private constructor(
    app: Context,
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = CompanionSettings(app)

    /** Trial / unlock state and the store; [submit] checks it before every user message. */
    val licensing = Licensing.get(app)

    /** Forwards to the visible activity's PermissionRequester (see [SessionPermissionRequester]). */
    val permissions = SessionPermissionRequester()

    @Volatile private var lastInputAt = SystemClock.elapsedRealtime()

    /** Time since the user last typed or answered a card (the sleepy rule's input). */
    fun msSinceLastInput(): Long = SystemClock.elapsedRealtime() - lastInputAt

    /**
     * The one tool registry. It owns approvals and their expiry; the home-screen overlay observes
     * [ToolRegistry.pendingRequests] to hold up the card (ASKING) while one is pending.
     */
    val tools = ToolRegistry(ActionTools.all(app), clock = SystemClock::elapsedRealtime, expiryScope = scope)

    val controller =
        ChatController(
            // One monotonic clock for approval expiry in both (changing the phone's time can't stretch the 2 minutes).
            // The registry owns approval expiry: its timers run in the session scope on elapsedRealtime.
            tools = tools,
            backend = EchoLlmBackend(),
            systemPrompt = PersonaPrompt.load(app),
            // ASKING while an approval is pending comes from the registry inside the controller. While the home-screen
            // overlay is showing her, sleepy is SLEEPY_OVERLAY (OverlayHooks.overlayVisible, reported by OverlayService).
            restingState = {
                restingState(msSinceLastInput(), LocalTime.now().hour, overlayVisible = OverlayHooks.isOverlayVisible())
            },
            permissionRequester = permissions,
            clock = SystemClock::elapsedRealtime,
            expiryScope = scope, // observes the registry's expiries: the card goes away even with no chat screen open
        )

    val companionName: StateFlow<String> =
        settings.companionName.stateIn(scope, SharingStarted.Eagerly, PersonaPrompt.DEFAULT_COMPANION_NAME)

    init {
        scope.launch { companionName.collect { controller.updateSystemPrompt(PersonaPrompt.load(app, it)) } }
        scope.launch {
            while (true) {
                delay(RESTING_CHECK_MS)
                controller.refreshResting() // IDLE -> SLEEPY after a long pause or at night
            }
        }
    }

    /** WAVE, then resting. Called each time a chat surface opens. */
    fun greet() = scope.launch { controller.greet() }

    /**
     * A message the user typed. Checks the entitlement first: [SendGate.Decision.SEND] counts it once and sends it;
     * [SendGate.Decision.PAYWALL] sends and counts nothing. [onDecision] runs on the main thread before the reply.
     */
    fun submit(
        text: String,
        onDecision: (SendGate.Decision) -> Unit,
    ) {
        scope.launch {
            val decision = licensing.sendGate.admit()
            onDecision(decision)
            if (decision == SendGate.Decision.SEND) {
                lastInputAt = SystemClock.elapsedRealtime()
                controller.send(text)
            }
        }
    }

    /** Allow ([accept]=true) or Not now on the approval card. */
    fun confirm(accept: Boolean) = input { controller.respondToConfirmation(accept) }

    fun permissionResult(granted: Boolean) = input { controller.onPermissionResult(granted) }

    /** Allow on a permission card when a real requester is attached: it asks Android, then re-dispatches. */
    fun allowPermission() = input { controller.allowPermission() }

    private fun input(block: suspend () -> Unit) {
        lastInputAt = SystemClock.elapsedRealtime()
        scope.launch { block() }
    }

    companion object {
        private const val RESTING_CHECK_MS = 30_000L

        @Volatile private var instance: ChatSession? = null

        fun get(context: Context): ChatSession =
            instance ?: synchronized(this) { instance ?: ChatSession(context.applicationContext).also { instance = it } }
    }
}
