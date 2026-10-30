package com.kokannadian.companion.app.overlay

import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.apps.PendingResume
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.tools.ToolNames
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.time.Duration

/**
 * get_app resume when the user comes back to the home-screen overlay (not a chat screen): Maya goes ASKING with
 * "{App} is installed. Want me to finish what you asked?"; a tap asks for a FRESH approval card and opens the chat.
 * Nothing ever runs without Allow. Uses the real ChatSession / ToolRegistry / ActionsGraph.
 *
 * The "installed" app is this app's own package (it has a launcher activity in every test process), shown as
 * "Spotify"; a made-up package stands for one that isn't installed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class ResumeOverlayTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val session get() = ChatSession.get(app)
    private val pending get() = ActionsGraph.get(app).pendingResume
    private var service: ServiceController<OverlayService>? = null
    private var chatStarted = 0

    /** The request that sent the user to the store (e.g. "start a 5 minute timer in Spotify's clock"); binds without a real app. */
    private val timerArgs = """{"seconds":300}"""

    @Before fun allowReceivers() = allowNotExportedReceivers(app) // API < 33: see ApiLevelCompat.kt

    @Before fun setUp() {
        // The resume's file hops stay on the main looper, so [settle] drives everything with virtual time (no IO
        // threads racing a wall clock under load: docs/qa/FLAKY.md).
        session.io = Dispatchers.Main.immediate
        pinAvatarClock(10) // daytime (#73)
        ShadowSettings.setCanDrawOverlays(true)
        settle()
        clearCards()
        pending.clear()
        session.resume.resetForTests()
    }

    @After fun tearDown() {
        unpinAvatarClock()
        runCatching { service?.destroy() }
        repeat(chatStarted) { ChatForeground.onStop() }
        clearCards()
        pending.clear()
        session.resume.resetForTests()
        OverlayHooks.reportVisible(false)
        session.io = Dispatchers.IO
    }

    /**
     * Deny anything left and let the controller finish its turn (its reaction delay runs on the main looper's clock):
     * a turn cut off by the end of a test would leave the process-wide ChatSession busy for the next one.
     */
    private fun clearCards() {
        session.tools.pendingRequests.value
            .forEach { session.tools.deny(it.id) }
        if (session.controller.state.value.pending != null) session.confirm(false)
        settle { !session.controller.state.value.busy && session.controller.state.value.pending == null }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
        settle()
    }

    /**
     * Advances the main looper's virtual clock in 20 ms steps (the controller's turn has a short reaction delay; the
     * resume's file hops run on the main looper too, see [setUp]) until [until] holds: at most [MAX_STEPS] steps
     * (10 s virtual, under the 12 s hint timeout and the 2-minute card expiry, which is why this never uses
     * runToEndOfTasks / runUiThreadTasksIncludingDelayedTasks). Without [until], [SHORT_STEPS] steps (300 ms).
     * No Thread.sleep: the only wall clock is a [HANG_GUARD_MS] cap against a hang.
     */
    private fun settle(until: (() -> Boolean)? = null) {
        val looper = shadowOf(Looper.getMainLooper())
        val wallEnd = System.currentTimeMillis() + HANG_GUARD_MS
        repeat(if (until == null) SHORT_STEPS else MAX_STEPS) {
            if (until?.invoke() == true) return
            check(System.currentTimeMillis() < wallEnd) { "settle hung for ${HANG_GUARD_MS / 1000} s" }
            looper.idleFor(Duration.ofMillis(STEP_MS))
        }
        looper.idle()
    }

    private fun waitFor(
        what: String,
        cond: () -> Boolean,
    ) {
        settle(cond)
        assertTrue(what, cond())
    }

    /**
     * For the one test on the real [Dispatchers.IO] hop: waits for a **real** thread without moving virtual time
     * (`idle()` runs only what is already due, so the 12 s hint timeout and the 2-minute expiry can't fire however long
     * the IO thread takes under load). Polls until [cond] or the [HANG_GUARD_MS] wall cap, which only catches a hang.
     */
    private fun waitForIoThread(
        what: String,
        cond: () -> Boolean,
    ) {
        val looper = shadowOf(Looper.getMainLooper())
        val wallEnd = System.currentTimeMillis() + HANG_GUARD_MS
        while (!cond() && System.currentTimeMillis() < wallEnd) {
            looper.idle()
            if (!cond()) Thread.sleep(5)
        }
        assertTrue("$what (real IO thread, ${HANG_GUARD_MS / 1000} s cap)", cond())
    }

    private fun remember(
        pkg: String = app.packageName,
        savedAt: Long = System.currentTimeMillis(),
    ) = pending.put(PendingResume(ToolNames.START_TIMER, timerArgs, "Spotify", pkg, savedAt))

    private fun startOverlay(): OverlayService {
        val c = Robolectric.buildService(OverlayService::class.java).create()
        service = c
        settle()
        return c.get()
    }

    private fun chatInFront() {
        ChatForeground.onStart()
        chatStarted++
    }

    private fun nothingRan(s: OverlayService?) {
        // Running start_timer would fire AlarmClock.ACTION_SET_TIMER; only the chat (MainActivity) may have been opened.
        val started = mutableListOf<Intent>()
        s?.let { generateSequence { shadowOf(it).nextStartedActivity }.toCollection(started) }
        generateSequence { shadowOf(app).nextStartedActivity }.toCollection(started)
        assertTrue("opened only the chat: $started", started.all { it.component?.className == MainActivity::class.java.name })
        assertTrue(started.none { it.action == android.provider.AlarmClock.ACTION_SET_TIMER })
    }

    @Test fun overlayComingBackShowsAskingAndTheBubbleButNoCard() {
        remember()
        val s = startOverlay() // becomes visible -> check
        waitFor("hint shown") { s.resumeHintForTest != null }
        assertEquals("Spotify is installed. Want me to finish what you asked?", s.lastBubbleTextForTest)
        assertTrue("the hint bubble takes taps", s.bubbleTappableForTest)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400)) // a few ticks
        assertEquals(AvatarState.ASKING, s.machineForTest.state)
        assertTrue(
            "no card until she's tapped",
            session.tools.pendingRequests.value
                .isEmpty(),
        )
        assertNotNull("entry kept", pending.get())
        nothingRan(s)
    }

    @Test fun tappingMayaAsksForAFreshCardAndOpensTheChat() {
        remember()
        val s = startOverlay()
        waitFor("hint") { s.resumeHintForTest != null }
        s.onTap()
        waitFor("card") {
            session.tools.pendingRequests.value
                .isNotEmpty()
        }
        val req =
            session.tools.pendingRequests.value
                .single()
        assertEquals(ToolNames.START_TIMER, req.tool)
        val card = session.controller.state.value.pending as PendingAction.Confirm
        assertEquals(req.id, card.request!!.id)
        assertTrue(card.prompt, card.prompt.startsWith("Spotify is installed now."))
        waitFor("entry cleared once the card is shown") { pending.get() == null }
        assertNull(s.resumeHintForTest)
        settle()
        val opened = shadowOf(s).nextStartedActivity
        assertEquals(MainActivity::class.java.name, opened?.component?.className)
        nothingRan(s)
    }

    @Test fun tappingTheBubbleWorksTooAndDenyRunsNothing() {
        // Even with "don't ask again" on, the resume card asks (ToolRegistry.requestApproval).
        assertTrue(session.tools.setAutoApprove(ToolNames.START_TIMER, true))
        try {
            remember()
            val s = startOverlay()
            waitFor("hint") { s.bubbleTappableForTest }
            s.tapBubbleForTest()
            waitFor("card") {
                session.tools.pendingRequests.value
                    .isNotEmpty()
            }
            nothingRan(s)
            session.confirm(false)
            waitFor("denied: no card left") {
                session.tools.pendingRequests.value
                    .isEmpty()
            }
            waitFor("entry cleared") { pending.get() == null }
            nothingRan(s)
        } finally {
            session.tools.setAutoApprove(ToolNames.START_TIMER, false)
        }
    }

    @Test fun notInstalledYetShowsNothing() {
        remember(pkg = "com.example.not.installed")
        val s = startOverlay()
        settle()
        assertNull(s.resumeHintForTest)
        assertNotNull(pending.get())
        assertTrue(
            session.tools.pendingRequests.value
                .isEmpty(),
        )
    }

    @Test fun expiredEntryIsDroppedAndNeverOffered() {
        remember(savedAt = System.currentTimeMillis() - 31 * 60_000L)
        val s = startOverlay()
        settle()
        assertNull(s.resumeHintForTest)
        waitFor("cleared on expiry") { pending.get() == null }
        assertTrue(
            session.tools.pendingRequests.value
                .isEmpty(),
        )
    }

    @Test fun hintTimesOutAndIsNotShownAgain() {
        remember()
        val s = startOverlay()
        waitFor("hint") { s.resumeHintForTest != null }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(OverlayService.RESUME_HINT_MS + 100))
        assertNull(s.resumeHintForTest)
        session.offerPendingResume() // e.g. back on the home screen again
        settle()
        assertNull("deduped", s.resumeHintForTest)
        assertNotNull("still offered when the chat opens", pending.get())
        chatInFront()
        session.offerPendingResume()
        waitFor("card in the chat") { session.tools.pendingRequests.value.size == 1 }
    }

    @Test fun neverOverAPendingCard() {
        remember()
        chatInFront()
        session.offerPendingResume()
        waitFor("first card") { session.tools.pendingRequests.value.size == 1 }
        waitFor("its entry cleared") { pending.get() == null }
        remember(savedAt = System.currentTimeMillis() + 1) // another one waiting
        session.offerPendingResume()
        settle()
        assertEquals("the pending card is not replaced", 1, session.tools.pendingRequests.value.size)
        assertNotNull(pending.get())
    }

    @Test fun processStartWithTheChatInFrontOffersOneCard() {
        remember()
        chatInFront()
        val life = ProcessLifecycleOwner.get().lifecycle as LifecycleRegistry
        settle() // ChatSession registered its observer
        life.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        life.handleLifecycleEvent(Lifecycle.Event.ON_START) // app back in front
        session.offerPendingResume() // and the chat's own onResume at the same moment
        waitFor("card") {
            session.tools.pendingRequests.value
                .isNotEmpty()
        }
        settle()
        assertEquals("deduped: one card", 1, session.tools.pendingRequests.value.size)
        waitFor("entry cleared") { pending.get() == null }
        nothingRan(null)
    }

    @Test fun processStartWithOnlyTheOverlayShowsTheHint() {
        val s = startOverlay()
        remember()
        val life = ProcessLifecycleOwner.get().lifecycle as LifecycleRegistry
        life.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        life.handleLifecycleEvent(Lifecycle.Event.ON_START)
        waitFor("hint") { s.resumeHintForTest != null }
        assertTrue(
            session.tools.pendingRequests.value
                .isEmpty(),
        )
    }

    /**
     * Same flow as [tappingMayaAsksForAFreshCardAndOpensTheChat] but on the app's real [Dispatchers.IO], so the
     * thread hop in ChatSession.resume (ready + clear) stays covered. Deterministic: every IO-dependent step waits on its
     * condition ([waitForIoThread], no virtual time while waiting); only the card's word-by-word stream, which runs on
     * the main looper, gets virtual time ([settle] until the turn ends).
     */
    @Test fun realIoDispatcherHopShowsTheHintAndClearsTheEntry() {
        session.io = Dispatchers.IO
        remember()
        val s = startOverlay()
        waitForIoThread("hint after ready() on IO") { s.resumeHintForTest != null }
        s.onTap()
        waitForIoThread("card after ready() on IO") {
            session.tools.pendingRequests.value
                .isNotEmpty()
        }
        settle { !session.controller.state.value.busy } // the prompt streams on the main looper's clock
        waitForIoThread("entry cleared by clear() on IO") { pending.get() == null }
        assertEquals(
            ToolNames.START_TIMER,
            session.tools.pendingRequests.value
                .single()
                .tool,
        )
        assertNull(s.resumeHintForTest)
        nothingRan(s)
    }

    @Test fun settleUsesVirtualTimeAndStaysUnderTheHintTimeout() {
        assertEquals(Dispatchers.Main.immediate, session.io)
        assertTrue(STEP_MS * MAX_STEPS < OverlayService.RESUME_HINT_MS)
        val before = android.os.SystemClock.uptimeMillis()
        val wallBefore = System.currentTimeMillis()
        settle { false }
        assertEquals(STEP_MS * MAX_STEPS, android.os.SystemClock.uptimeMillis() - before)
        assertTrue("no wall-clock waiting", System.currentTimeMillis() - wallBefore < HANG_GUARD_MS)
    }

    @Test fun packageAddedWhileOnTheHomeScreenShowsTheHint() {
        val s = startOverlay()
        remember()
        app.sendBroadcast(Intent(Intent.ACTION_PACKAGE_ADDED, android.net.Uri.parse("package:${app.packageName}")))
        waitFor("hint") { s.resumeHintForTest != null }
    }

    private companion object {
        const val STEP_MS = 20L
        const val MAX_STEPS = 500
        const val SHORT_STEPS = 15
        const val HANG_GUARD_MS = 30_000L
    }
}
