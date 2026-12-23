package com.kokannadian.companion.app.overlay

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.kokannadian.companion.R
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.chat.ResumeCoordinator
import com.kokannadian.companion.app.ui.theme.CompanionVisuals
import com.kokannadian.companion.avatar.OverlaySpriteSets
import com.kokannadian.companion.avatar.OverlaySpriteView
import com.kokannadian.companion.core.avatar.restingState
import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.overlay.OverlayHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import com.kokannadian.companion.actions.R as ActionsR

/**
 * Floating Maya on the home screen (opt-in, see [OverlayController]). A foreground service of type specialUse
 * ("floating_companion_overlay") with a low-importance notification (Hide/Show, Stop) that owns up to four small
 * TYPE_APPLICATION_OVERLAY windows: Maya herself (exactly her size, not focusable), the "×" stop target while she is
 * dragged, her speech bubble and the double-tap menu. Animation runs on one main-thread Handler ticker capped at 12 fps
 * (6 in Battery Saver), with no wakelocks, and stops completely while she is hidden (screen off, lock, chat in front,
 * Hide). START_NOT_STICKY and never started at boot: after a kill she stays off until the app is opened again.
 */
class OverlayService :
    Service(),
    OverlayHost,
    OverlayGestureActions {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private lateinit var session: ChatSession
    private lateinit var machine: OverlayStateMachine
    private lateinit var classifier: OverlayGestureClassifier
    private lateinit var router: OverlayGestureRouter

    @VisibleForTesting internal val routerForTest: OverlayGestureRouter get() = router

    @VisibleForTesting internal val machineForTest: OverlayStateMachine get() = machine

    /** The last text asked of [showBubble], shown or not (tests). */
    @VisibleForTesting internal var lastBubbleTextForTest: String? = null
        private set

    /**
     * Starts the chat / push-to-talk from Maya's taps under Android 14/15's background-launch rules, falling back to a
     * "Tap to open" notification or bubble ([OverlayLauncher]). Tests swap it before tapping.
     */
    @VisibleForTesting internal var launcher: OverlayLauncher =
        OverlayLauncher(this, bubble = { text, onTap -> showTapBubble(text, onTap) })

    /** Tests: the same launcher with a fake start (e.g. one that throws) and/or process lifecycle. */
    @VisibleForTesting internal fun replaceLauncherForTest(
        start: (Intent) -> Unit = { startActivity(it) },
        lifecycle: (() -> androidx.lifecycle.Lifecycle)? = null,
    ): OverlayLauncher {
        val bubble = { text: String, onTap: () -> Unit -> showTapBubble(text, onTap) }
        launcher =
            if (lifecycle == null) {
                OverlayLauncher(this, bubble = bubble, start = start)
            } else {
                OverlayLauncher(this, bubble = bubble, start = start, lifecycle = lifecycle)
            }
        return launcher
    }

    private lateinit var mayaRoot: FrameLayout
    private lateinit var sprite: OverlaySpriteView
    private lateinit var mayaParams: WindowManager.LayoutParams
    private var mayaAdded = false

    private var dismissView: TextView? = null
    private var bubbleView: TextView? = null
    private var menuView: View? = null

    private var conditions = OverlayConditions()
    private var run = OverlayRunPolicy.runState(conditions)
    private var approvalPending = false

    /** Hour of day for the night-time sleepy state; [AvatarClock] (real clock) unless a test sets it. */
    @VisibleForTesting internal var hourOfDay: () -> Int = AvatarClock::hourOfDay

    /** get_app resume offered here (ResumeCoordinator.hint): ASKING + the tappable bubble; no card until tapped. */
    private var resumeHint: ResumeCoordinator.Hint? = null
    private var bubbleIsHint = false
    private var packageReceiverRegistered = false

    @VisibleForTesting internal val resumeHintForTest: ResumeCoordinator.Hint? get() = resumeHint

    @VisibleForTesting internal val bubbleTappableForTest: Boolean get() = bubbleIsHint && bubbleView != null

    /** Taps the hint bubble (tests): same path as a real tap on it. */
    @VisibleForTesting internal fun tapBubbleForTest() = bubbleView?.performClick()

    private var lastTickAt = 0L

    /** K8: the keyboard as Maya's own window sees it (usually never) and as the probe window sees it. */
    private var imeFromMaya = ImeState.HIDDEN
    private var imeFromProbe = ImeState.HIDDEN
    private var ime = ImeState.HIDDEN
    private var probe: View? = null
    private var probeAdded = false

    /** The keyboard Maya is avoiding now (tests). */
    @VisibleForTesting internal val imeForTest: ImeState get() = ime

    /** Whether the keyboard probe window is on screen (tests). */
    @VisibleForTesting internal val imeProbeAddedForTest: Boolean get() = probeAdded

    /** Robolectric has no keyboard: a test sets what the probe reads (null = read the real probe). */
    private var probeReadingForTest: ImeState? = null

    /** What the probe reads from now on (tests; on a phone [readProbe] reads the real window). */
    @VisibleForTesting internal fun onProbeImeForTest(state: ImeState) {
        probeReadingForTest = state
        onIme(probe = state)
    }

    private var receiversRegistered = false

    private val ticker = Runnable { tick() }
    private val gestureTimer = Runnable { routeGestures(classifier.onTimer(SystemClock.uptimeMillis())) }
    private val hideBubbleRunnable = Runnable { removeBubble() }
    private val hideMenuRunnable = Runnable { removeMenu() }
    private val openChatRunnable = Runnable { openChat() }

    /** An app was installed (it's visible to us only if it has a launcher activity): maybe get_app's resume is ready. */
    private val packageReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (run.visible) session.offerPendingResume()
            }
        }

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                conditions =
                    when (intent.action) {
                        Intent.ACTION_SCREEN_OFF -> conditions.copy(screenOn = false, locked = true)
                        Intent.ACTION_SCREEN_ON -> conditions.copy(screenOn = true, locked = isLocked())
                        Intent.ACTION_USER_PRESENT -> conditions.copy(locked = false)
                        PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> conditions.copy(powerSave = isPowerSave())
                        else -> conditions
                    }
                applyConditions()
            }
        }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // Foreground first: startForegroundService() promised Android a startForeground(), and missing it crashes the
        // app even if the setup below fails.
        createChannel(this)
        startInForeground()
        wm = getSystemService(WindowManager::class.java)
        val chat = runCatching { sessionFor(this) }.getOrNull()
        if (chat == null) {
            // The chat session couldn't be built: no Maya this time, stop cleanly (nothing else is set up, so the
            // later callbacks see an uninitialized service and do nothing).
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        session = chat
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        machine =
            OverlayStateMachine(
                computeBounds(),
                sprites = OverlaySpriteSets.forSet(CompanionVisuals.avatarSet(session.active.value.profile)),
            )
        classifier = OverlayGestureClassifier(ViewConfiguration.get(this).scaledTouchSlop.toFloat())
        router = OverlayGestureRouter(this, voice = { OverlayHooks.voice }, approvalPending = { approvalPending })
        buildMaya()
        conditions =
            OverlayConditions(
                screenOn = getSystemService(PowerManager::class.java).isInteractive,
                locked = isLocked(),
                chatInForeground = ChatForeground.visible.value,
                powerSave = isPowerSave(),
            )
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiversRegistered = true
        val pkgFilter = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        ContextCompat.registerReceiver(this, packageReceiver, pkgFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        packageReceiverRegistered = true
        OverlayHooks.attachHost(this)
        scope.launch {
            session.tools.pendingRequests.collect {
                approvalPending = it.isNotEmpty()
                if (approvalPending) session.resume.dismissHint() // a real card is up: that one is the question now
            }
        }
        scope.launch { session.resume.hint.collect(::onResumeHint) }
        // The selected companion's art (roster #51), Maya's until Art ships theirs; follows a switch live.
        scope.launch { session.active.collect { machine.sprites = OverlaySpriteSets.forSet(CompanionVisuals.avatarSet(it.profile)) } }
        scope.launch {
            ChatForeground.visible.collect {
                conditions = conditions.copy(chatInForeground = it)
                applyConditions()
            }
        }
        applyConditions()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopMaya()
            return START_NOT_STICKY
        }
        if (!::machine.isInitialized) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_HIDE -> setHidden(true)
            ACTION_SHOW -> setHidden(false)
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::machine.isInitialized) {
            machine.updateBounds(computeBounds())
            render()
        }
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        launcher.release()
        scope.cancel()
        if (::machine.isInitialized) {
            router.dispatch(classifier.cancel())
            router.abortVoice()
            removeBubble()
            removeMenu()
            removeDismissTarget()
            removeMaya()
            sprite.release()
            OverlayHooks.detachHost(this)
        }
        if (receiversRegistered) unregisterReceiver(receiver)
        if (packageReceiverRegistered) unregisterReceiver(packageReceiver)
        super.onDestroy()
    }

    // ---- foreground + notification ----

    private fun startInForeground() {
        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        val name = if (::session.isInitialized) session.companionName.value else "" // only shown when hidden
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(this, name, hidden = conditions.hiddenByUser), type)
    }

    // ---- visibility ----

    private fun setHidden(hidden: Boolean) {
        conditions = conditions.copy(hiddenByUser = hidden)
        startInForeground() // refresh the Hide/Show action
        applyConditions()
    }

    /** Stop (notification, menu or ×): the switch goes off and stays off until the user turns her back on. */
    private fun stopMaya() {
        if (::machine.isInitialized) {
            router.dispatch(classifier.cancel())
            router.abortVoice()
        }
        switchOff(this)
        stopSelf()
    }

    private fun applyConditions() {
        if (!::machine.isInitialized) return
        val wasVisible = run.visible && mayaAdded
        run = OverlayRunPolicy.runState(conditions)
        if (run.visible) {
            addMaya()
            lastTickAt = SystemClock.uptimeMillis()
            main.removeCallbacks(ticker)
            tick()
        } else {
            main.removeCallbacks(ticker)
            routeGestures(classifier.cancel()) // drag ends; a held long-press is cancelled (Voice drops it)
            router.abortVoice()
            removeBubble()
            removeMenu()
            removeDismissTarget()
            removeMaya()
        }
        OverlayHooks.reportVisible(run.visible && mayaAdded)
        // Back on screen (home again, unlocked, chat closed, Show): maybe the app get_app opened the store for is in.
        if (run.visible && mayaAdded && !wasVisible) session.offerPendingResume()
    }

    // ---- get_app resume hint ----

    private fun onResumeHint(h: ResumeCoordinator.Hint?) {
        if (h != null && !mayaAdded) {
            session.resume.dismissHint() // not on screen after all: the chat will offer it instead
            return
        }
        resumeHint = h
        if (h != null) {
            showBubble(
                getString(R.string.overlay_resume_hint, h.appName),
                RESUME_HINT_MS,
                onTap = ::acceptResumeHint,
                description = getString(R.string.overlay_resume_hint_description, h.appName),
            )
        } else if (bubbleIsHint) {
            main.post { if (bubbleIsHint) removeBubble() }
        }
    }

    /**
     * Maya or her hint bubble tapped while she offers to finish a get_app request: ask for a **fresh** approval card
     * (ToolRegistry.requestApproval via the session) and open the chat, where the user chooses Allow or Not now.
     * Nothing runs here.
     */
    private fun acceptResumeHint() {
        removeMenu()
        main.removeCallbacks(openChatRunnable)
        session.acceptResumeHint { openChat() }
    }

    // ---- ticker ----

    private fun tick() {
        if (!run.visible) return
        val now = SystemClock.uptimeMillis()
        val env =
            OverlayEnv(
                mood = OverlayHooks.mood.value,
                resting =
                    restingState(
                        session.msSinceLastInput(),
                        hourOfDay(),
                        overlayVisible = true,
                        approvalPending = approvalPending || resumeHint != null, // ASKING: a card, or the resume offer
                    ),
                walking = run.walking,
            )
        val f = machine.tick(now - lastTickAt, env)
        lastTickAt = now
        draw(f)
        main.postDelayed(ticker, OverlayRunPolicy.frameIntervalMs(f.clip.fps, run.fpsCap))
    }

    private fun render() {
        if (mayaAdded) draw(machine.frame())
    }

    private fun draw(f: OverlayFrame) {
        sprite.show(f.clip, f.frame)
        if (mayaParams.x != f.x || mayaParams.y != f.y) {
            mayaParams.x = f.x
            mayaParams.y = f.y
            if (mayaAdded) wm.updateViewLayout(mayaRoot, mayaParams)
            positionBubble()
        }
    }

    // ---- windows ----

    private fun overlayParams(
        w: Int,
        h: Int,
        touchable: Boolean,
    ) = WindowManager
        .LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }

    @SuppressLint("ClickableViewAccessibility") // taps/long-press are classified by OverlayGestureClassifier
    private fun buildMaya() {
        val b = machine.bounds
        sprite = OverlaySpriteView(this)
        mayaRoot =
            FrameLayout(this).apply {
                addView(sprite, FrameLayout.LayoutParams(b.winW, b.winH))
                filterTouchesWhenObscured = true
                contentDescription = getString(R.string.overlay_maya_description, companionName())
                setOnTouchListener { _, e -> onMayaTouch(e) }
            }
        ViewCompat.setOnApplyWindowInsetsListener(mayaRoot) { _, insets ->
            // Rarely delivered to a not-focusable overlay above the keyboard; the probe below is the main signal (K8).
            val bottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            onIme(maya = ImeState(insets.isVisible(WindowInsetsCompat.Type.ime()) || bottom > 0, bottom))
            insets
        }
        mayaParams = overlayParams(b.winW, b.winH, touchable = true)
        val f = machine.frame()
        mayaParams.x = f.x
        mayaParams.y = f.y
    }

    private fun addMaya() {
        if (mayaAdded) return
        // "Display over other apps" can be turned off while she runs (Android only hides her windows): the next addView,
        // e.g. on screen-on with the app closed, would throw BadTokenException. Stop quietly instead.
        if (!Settings.canDrawOverlays(this) || runCatching { wm.addView(mayaRoot, mayaParams) }.isFailure) {
            stopSelf()
            return
        }
        mayaAdded = true
        addProbe()
    }

    private fun removeMaya() {
        removeProbe()
        if (!mayaAdded) return
        wm.removeView(mayaRoot)
        mayaAdded = false
    }

    // ---- keyboard probe (K8) ----

    /**
     * A transparent, untouchable, 1 px wide full-height overlay that the system lays out **behind** the keyboard
     * (FLAG_NOT_FOCUSABLE + FLAG_ALT_FOCUSABLE_IM) with SOFT_INPUT_ADJUST_RESIZE, so its insets (API 30+) and visible
     * frame show where the keyboard is. It never takes focus or touches (alpha 0 also keeps it out of Android 12+'s
     * untrusted-touch occlusion), needs no permission beyond the overlay one Maya already has, and goes with her.
     * If the system refuses it, Maya just doesn't avoid the keyboard (the pre-K8 behaviour).
     */
    private fun probeParams() =
        WindowManager
            .LayoutParams(
                PROBE_WIDTH_PX,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSPARENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                alpha = 0f
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }

    private val probeLayout = ViewTreeObserver.OnGlobalLayoutListener { readProbe() }

    private fun addProbe() {
        if (probeAdded) return
        val v =
            probe ?: View(this).also { v ->
                v.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                v.viewTreeObserver.addOnGlobalLayoutListener(probeLayout)
                ViewCompat.setOnApplyWindowInsetsListener(v) { _, insets ->
                    readProbe(insets)
                    insets
                }
                probe = v
            }
        val added = runCatching { wm.addView(v, probeParams()) }
        probeAdded = added.isSuccess
        if (probeAdded) OverlayImeDiagnostics.probeAdded() else OverlayImeDiagnostics.probeFailed(added.exceptionOrNull())
    }

    private fun removeProbe() {
        val v = probe
        if (probeAdded && v != null) runCatching { wm.removeView(v) }
        if (probeAdded) OverlayImeDiagnostics.probeRemoved()
        probeAdded = false
        onIme(probe = ImeState.HIDDEN)
    }

    private fun readProbe(insets: WindowInsetsCompat? = probe?.let { ViewCompat.getRootWindowInsets(it) }) {
        val v = probe ?: return
        if (!probeAdded) return
        probeReadingForTest?.let { return onIme(probe = it) }
        val frame = Rect().also { v.getWindowVisibleDisplayFrame(it) }.bottom.takeIf { it > 0 }
        val m = screen()
        val insetsVisible = insets?.isVisible(WindowInsetsCompat.Type.ime())
        val insetsBottom = insets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
        val minImePx = dp(MIN_IME_DP)
        val reading =
            OverlayImeSignal.fromProbe(
                insetsVisible = insetsVisible,
                insetsBottom = insetsBottom,
                visibleFrameBottom = frame,
                screenH = m.h,
                navBottom = m.navBottom,
                minImePx = minImePx,
            )
        OverlayImeDiagnostics.reading(reading, OverlayImeDiagnostics.sourceOf(reading, insetsVisible, insetsBottom, minImePx))
        onIme(probe = reading)
    }

    /** A reader saw the keyboard change: move the floor (and Maya) if the combined answer changed. */
    private fun onIme(
        maya: ImeState = imeFromMaya,
        probe: ImeState = imeFromProbe,
    ) {
        imeFromMaya = maya
        imeFromProbe = probe
        val now = OverlayImeSignal.combine(maya, probe)
        if (now == ime) return
        ime = now
        if (!::machine.isInitialized) return
        machine.updateBounds(computeBounds())
        render()
    }

    private fun onMayaTouch(e: MotionEvent): Boolean {
        val t = e.eventTime
        val g =
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> classifier.onDown(e.rawX, e.rawY, t)
                MotionEvent.ACTION_MOVE -> classifier.onMove(e.rawX, e.rawY, t)
                MotionEvent.ACTION_UP -> classifier.onUp(e.rawX, e.rawY, t)
                MotionEvent.ACTION_CANCEL -> classifier.cancel()
                else -> emptyList()
            }
        routeGestures(g)
        return true
    }

    private fun routeGestures(g: List<OverlayGesture>) {
        router.dispatch(g)
        main.removeCallbacks(gestureTimer)
        classifier.nextDeadline()?.let { main.postAtTime(gestureTimer, it) }
    }

    // ---- gesture actions ----

    override fun onTap() {
        removeMenu()
        machine.tap()
        if (resumeHint != null) {
            acceptResumeHint()
            return
        }
        main.removeCallbacks(openChatRunnable)
        main.postDelayed(openChatRunnable, OPEN_CHAT_DELAY_MS) // let the hop start first
    }

    override fun onMenu() {
        main.removeCallbacks(openChatRunnable)
        showMenu()
    }

    override fun onDragStart(
        x: Float,
        y: Float,
    ) {
        removeMenu()
        machine.startDrag(x, y)
        showDismissTarget()
        render()
    }

    override fun onDragMove(
        x: Float,
        y: Float,
    ) {
        machine.drag(x, y)
        highlightDismiss(overDismiss(x, y))
        render()
    }

    override fun onDragEnd(
        x: Float,
        y: Float,
        cancelled: Boolean,
    ) {
        val stop = !cancelled && overDismiss(x, y)
        removeDismissTarget()
        if (stop) {
            stopMaya()
            return
        }
        machine.endDrag(x, y)
        render()
    }

    override fun anchor(): OverlayAnchor = OverlayAnchor(mayaParams.x, mayaParams.y, mayaParams.width, mayaParams.height)

    /** The chat (menu, single tap after its delay, the resume hint), via [launcher]. */
    private fun openChat() {
        launcher.launch(openChatIntent(this), OverlayLauncher.Target.CHAT, overlayVisible = run.visible && mayaAdded)
    }

    /** A tappable "Tap to open" bubble for [OverlayLauncher] when notifications are off; false if she isn't shown. */
    private fun showTapBubble(
        text: String,
        onTap: () -> Unit,
    ): Boolean {
        if (!mayaAdded) return false
        showBubble(text, OPEN_FALLBACK_BUBBLE_MS, onTap = {
            removeBubble()
            onTap() // a new touch on her visible window: the retry is allowed to start the activity
        }, description = text)
        return true
    }

    /**
     * Long-press fired: hand the press to the app's push-to-talk screen (it records, never this service). Until
     * Companion Voice ships that screen nothing resolves, so say so in her bubble instead of crashing.
     */
    override fun onPushToTalk() {
        val shown = run.visible && mayaAdded
        if (!startPushToTalk(this) { launcher.launch(it, OverlayLauncher.Target.VOICE, overlayVisible = shown) }) {
            showBubble(getString(R.string.overlay_voice_not_ready), VOICE_NOT_READY_MS)
        }
    }

    // ---- × target ----

    private fun dismissCenter(): Pair<Float, Float> {
        val b = machine.bounds
        return b.screenW / 2f to b.floorY - dp(DISMISS_SIZE_DP) * 1.5f
    }

    private fun overDismiss(
        x: Float,
        y: Float,
    ): Boolean {
        val (cx, cy) = dismissCenter()
        return OverlayGeometry.overDismissTarget(x, y, cx, cy, dp(DISMISS_SIZE_DP).toFloat())
    }

    private fun showDismissTarget() {
        if (dismissView != null) return
        val size = dp(DISMISS_SIZE_DP)
        val v =
            TextView(themed()).apply {
                text = "×"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL }
                contentDescription = getString(R.string.overlay_dismiss_description)
            }
        val (cx, cy) = dismissCenter()
        val p =
            overlayParams(size, size, touchable = false).apply {
                x = (cx - size / 2).toInt()
                y = (cy - size / 2).toInt()
            }
        wm.addView(v, p)
        dismissView = v
        highlightDismiss(false)
    }

    private fun highlightDismiss(over: Boolean) {
        (dismissView?.background as? GradientDrawable)?.setColor(if (over) DISMISS_HOT else DISMISS_IDLE)
    }

    private fun removeDismissTarget() {
        dismissView?.let { wm.removeView(it) }
        dismissView = null
    }

    // ---- bubble (OverlayHost) ----

    override fun showBubble(
        text: String,
        durationMs: Long,
    ) = showBubble(text, durationMs, onTap = null)

    /** [onTap] != null: a tappable bubble (only the get_app resume hint), otherwise touches pass through it. */
    private fun showBubble(
        text: String,
        durationMs: Long,
        onTap: (() -> Unit)?,
        description: String? = null,
    ) {
        lastBubbleTextForTest = text
        main.post {
            if (!mayaAdded) return@post
            removeBubble()
            val v =
                TextView(themed()).apply {
                    this.text = text
                    maxLines = BUBBLE_MAX_LINES
                    ellipsize = TextUtils.TruncateAt.END
                    maxWidth = dp(BUBBLE_MAX_WIDTH_DP)
                    setTextColor(ContextCompat.getColor(context, R.color.companion_overlay_on_surface))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    val pad = dp(10)
                    setPadding(pad, pad / 2 + 2, pad, pad / 2 + 2)
                    background = roundRect(ContextCompat.getColor(context, R.color.companion_overlay_surface))
                }
            v.measure(
                View.MeasureSpec.makeMeasureSpec(dp(BUBBLE_MAX_WIDTH_DP), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            val p = overlayParams(v.measuredWidth, v.measuredHeight, touchable = onTap != null)
            if (onTap != null) {
                v.contentDescription = description
                v.filterTouchesWhenObscured = true
                v.isClickable = true
                v.setOnClickListener { onTap() }
            }
            bubbleIsHint = onTap != null
            bubbleView = v
            bubbleParams = p
            placeBubble(p)
            if (runCatching { wm.addView(v, p) }.isFailure) { // overlay access revoked while she was up (see addMaya)
                bubbleView = null
                stopSelf()
                return@post
            }
            main.removeCallbacks(hideBubbleRunnable)
            main.postDelayed(hideBubbleRunnable, durationMs.coerceAtLeast(0))
        }
    }

    override fun hideBubble() {
        main.post { removeBubble() }
    }

    private var bubbleParams: WindowManager.LayoutParams? = null

    private fun placeBubble(p: WindowManager.LayoutParams) {
        val pos =
            OverlayGeometry.bubblePos(
                mayaParams.x,
                mayaParams.y,
                mayaParams.width,
                mayaParams.height,
                p.width,
                p.height,
                machine.bounds,
                gap = dp(4),
            )
        p.x = pos.x
        p.y = pos.y
    }

    private fun positionBubble() {
        val v = bubbleView ?: return
        val p = bubbleParams ?: return
        placeBubble(p)
        wm.updateViewLayout(v, p)
    }

    private fun removeBubble() {
        main.removeCallbacks(hideBubbleRunnable)
        bubbleView?.let { wm.removeView(it) }
        bubbleView = null
        bubbleParams = null
        if (bubbleIsHint) {
            bubbleIsHint = false
            session.resume.dismissHint() // timed out, replaced or hidden: stop asking here (the entry stays)
        }
    }

    // ---- double-tap menu ----

    @SuppressLint("ClickableViewAccessibility") // ACTION_OUTSIDE only closes the menu; the buttons are real buttons
    private fun showMenu() {
        removeMenu()
        val ctx = themed()
        val menu =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = roundRect(ContextCompat.getColor(ctx, R.color.companion_overlay_surface))
                setPadding(dp(4), dp(4), dp(4), dp(4))
                elevation = dp(4).toFloat()
            }

        fun item(
            label: String,
            action: () -> Unit,
        ) = Button(ctx).apply {
            text = label
            isAllCaps = false
            filterTouchesWhenObscured = true
            setOnClickListener {
                removeMenu()
                action()
            }
            menu.addView(this, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        item(getString(R.string.overlay_menu_open_chat)) { openChat() }
        item(getString(R.string.overlay_menu_hide)) { setHidden(true) }
        item(getString(R.string.overlay_menu_stop, companionName())) { stopMaya() }
        menu.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val p =
            overlayParams(menu.measuredWidth, menu.measuredHeight, touchable = true).apply {
                flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            }
        val pos =
            OverlayGeometry.bubblePos(
                mayaParams.x,
                mayaParams.y,
                mayaParams.width,
                mayaParams.height,
                p.width,
                p.height,
                machine.bounds,
                gap = dp(4),
            )
        p.x = pos.x
        p.y = pos.y
        menu.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) removeMenu()
            false
        }
        wm.addView(menu, p)
        menuView = menu
        main.postDelayed(hideMenuRunnable, MENU_TIMEOUT_MS)
    }

    private fun removeMenu() {
        main.removeCallbacks(hideMenuRunnable)
        menuView?.let { wm.removeView(it) }
        menuView = null
    }

    // ---- helpers ----

    private fun companionName(): String = session.companionName.value

    private fun themed() = ContextThemeWrapper(this, R.style.Theme_Companion)

    private fun roundRect(color: Int) =
        GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(color)
            setStroke(dp(1), BUBBLE_STROKE)
        }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun isLocked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private fun isPowerSave() = getSystemService(PowerManager::class.java).isPowerSaveMode

    private class Screen(
        val w: Int,
        val h: Int,
        val navBottom: Int,
        val top: Int,
    )

    /** Screen size and the floor: above the navigation bar and the keyboard ([OverlayImeAvoidance]). */
    private fun computeBounds(): OverlayBounds {
        val m = screen()
        val winH = dp(MAYA_H_DP)
        return OverlayBounds(
            screenW = m.w,
            screenH = m.h,
            floorY = OverlayImeAvoidance.floorY(m.h, m.navBottom, ime, m.top, winH),
            winW = dp(MAYA_W_DP),
            winH = winH,
            topY = m.top,
            restFloorY = OverlayImeAvoidance.floorY(m.h, m.navBottom, ImeState.HIDDEN, m.top, winH),
        )
    }

    private fun screen(): Screen {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val m = wm.maximumWindowMetrics
            // An empty window bounds (seen from a Service context under Robolectric) would put the floor at 0 and
            // make every keyboard height 0 (K8): fall back to the display metrics, as before R.
            if (!m.bounds.isEmpty) {
                val ins = m.windowInsets.getInsets(WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout())
                val status = m.windowInsets.getInsets(WindowInsets.Type.statusBars())
                return Screen(m.bounds.width(), m.bounds.height(), ins.bottom, status.top)
            }
        }
        val dm = resources.displayMetrics
        // displayMetrics excludes the nav bar before R
        return Screen(dm.widthPixels, dm.heightPixels + dp(LEGACY_NAV_DP), dp(LEGACY_NAV_DP), dp(LEGACY_STATUS_DP))
    }

    companion object {
        const val ACTION_HIDE = "com.kokannadian.companion.overlay.HIDE"
        const val ACTION_SHOW = "com.kokannadian.companion.overlay.SHOW"
        const val ACTION_STOP = "com.kokannadian.companion.overlay.STOP"
        const val CHANNEL_ID = "maya_overlay"
        const val NOTIFICATION_ID = 4201

        /** Maya's window: 3:4 like the art. */
        const val MAYA_W_DP = 72
        const val MAYA_H_DP = 96
        private const val DISMISS_SIZE_DP = 56
        private const val BUBBLE_MAX_WIDTH_DP = 220
        private const val BUBBLE_MAX_LINES = 3
        private const val OPEN_CHAT_DELAY_MS = 300L
        private const val MENU_TIMEOUT_MS = 6_000L
        internal const val VOICE_NOT_READY_MS = 3_000L
        internal const val OPEN_FALLBACK_BUBBLE_MS = 8_000L

        /** How long the resume hint (and ASKING) stays up on the overlay before she lets it go. */
        internal const val RESUME_HINT_MS = 12_000L
        private const val LEGACY_NAV_DP = 48
        private const val LEGACY_STATUS_DP = 24

        /** K8 probe window width, and the smallest bottom cut that counts as a keyboard (not a bar). */
        private const val PROBE_WIDTH_PX = 1
        internal const val MIN_IME_DP = 80
        private const val DISMISS_IDLE = 0xCC444444.toInt()
        private const val DISMISS_HOT = 0xEED32F2F.toInt()
        private const val BUBBLE_STROKE = 0x33000000

        /**
         * Starts Maya if "Display over other apps" is granted. Returns false (overlay stays off for this open, nothing
         * crashes) when Android refuses the foreground-service start: ForegroundServiceStartNotAllowedException (an
         * IllegalStateException, API 31+) when the app is already in the background, e.g. the user left during the splash
         * on Android 15+, where holding SYSTEM_ALERT_WINDOW alone no longer exempts it. The switch keeps its value, so
         * the next app open tries again.
         */
        fun start(context: Context): Boolean = start(context) { ContextCompat.startForegroundService(context, it) }

        @VisibleForTesting
        internal fun start(
            context: Context,
            startService: (Intent) -> Unit,
        ): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            return try {
                startService(Intent(context, OverlayService::class.java))
                true
            } catch (e: IllegalStateException) {
                false // refused this time; nothing logged (R14: the app logs nothing)
            }
        }

        /** Persists the overlay switch as off (and drops a half-finished turn-on), as the toggle's Off does. */
        internal fun switchOff(context: Context) {
            val prefs = OverlayPrefs(context)
            prefs.enabled = false
            prefs.pendingGrant = false
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }

        /** Brings MainActivity (the chat, with any pending approval card) forward. */
        fun openChatIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        /** The app's own push-to-talk screen ([OverlayHooks.ACTION_PUSH_TO_TALK], this package only), as a new task. */
        fun pushToTalkIntent(context: Context): Intent =
            Intent(OverlayHooks.ACTION_PUSH_TO_TALK)
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        /**
         * Starts [pushToTalkIntent] if an activity in this app handles it (Companion Voice ships that screen) and
         * returns true; otherwise does nothing and returns false, so the overlay never crashes before Voice lands.
         */
        internal fun startPushToTalk(
            context: Context,
            start: (Intent) -> Unit,
        ): Boolean {
            val intent = pushToTalkIntent(context)
            if (intent.resolveActivity(context.packageManager) == null) return false
            start(intent)
            return true
        }

        /** How the service gets the process's chat session; tests swap it for one that throws. */
        @VisibleForTesting internal var sessionFor: (Context) -> ChatSession = { ChatSession.get(it) }

        internal fun createChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            val ch =
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.overlay_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.overlay_channel_description)
                    setShowBadge(false)
                }
            nm.createNotificationChannel(ch)
        }

        private fun servicePending(
            context: Context,
            action: String,
            code: Int,
        ): PendingIntent =
            PendingIntent.getService(
                context,
                code,
                Intent(context, OverlayService::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        internal fun buildNotification(
            context: Context,
            companionName: String,
            hidden: Boolean,
        ): Notification {
            val open =
                PendingIntent.getActivity(
                    context,
                    0,
                    openChatIntent(context),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            val toggle =
                if (hidden) {
                    NotificationCompat.Action(0, context.getString(R.string.overlay_action_show), servicePending(context, ACTION_SHOW, 1))
                } else {
                    NotificationCompat.Action(0, context.getString(R.string.overlay_action_hide), servicePending(context, ACTION_HIDE, 2))
                }
            val text =
                if (hidden) {
                    context.getString(R.string.overlay_notification_text_hidden, companionName)
                } else {
                    context.getString(R.string.overlay_notification_text)
                }
            return NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(ActionsR.drawable.ic_stat_companion)
                .setContentTitle(
                    context.getString(
                        if (hidden) R.string.overlay_notification_title_hidden else R.string.overlay_notification_title,
                        companionName,
                    ),
                ).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(toggle)
                .addAction(
                    NotificationCompat.Action(0, context.getString(R.string.overlay_action_stop), servicePending(context, ACTION_STOP, 3)),
                ).build()
        }
    }
}
