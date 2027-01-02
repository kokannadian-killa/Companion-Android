package com.kokannadian.companion.app.chat

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.R
import com.kokannadian.companion.actions.ActionTools
import com.kokannadian.companion.actions.ResumeOffer
import com.kokannadian.companion.actions.reminders.CompanionNameMirror
import com.kokannadian.companion.actions.reminders.ToolCopy
import com.kokannadian.companion.app.licensing.Licensing
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.overlay.AvatarClock
import com.kokannadian.companion.app.overlay.ChatForeground
import com.kokannadian.companion.app.safety.AiNoticeGate
import com.kokannadian.companion.app.safety.SafetyGate
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.app.safety.SafetyStep
import com.kokannadian.companion.app.settings.ActiveCompanion
import com.kokannadian.companion.app.settings.CompanionSettings
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.EchoLlmBackend
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.collectEach
import com.kokannadian.companion.chat.compliance.AgeGate
import com.kokannadian.companion.chat.compliance.AiNoticeSchedule
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.llm.ApprovedModelDownload
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.DeviceMemory
import com.kokannadian.companion.chat.llm.LlamaCppEngine
import com.kokannadian.companion.chat.llm.LlmEngine
import com.kokannadian.companion.chat.llm.LlmTimingLog
import com.kokannadian.companion.chat.llm.LocalLlmBackend
import com.kokannadian.companion.chat.llm.ModelDownloader
import com.kokannadian.companion.chat.llm.ModelSetup
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.chat.llm.SwitchableLlmBackend
import com.kokannadian.companion.chat.report.ReportStore
import com.kokannadian.companion.chat.report.ReportsRepository
import com.kokannadian.companion.chat.safety.LlmYesNoCrisisCheck
import com.kokannadian.companion.core.avatar.restingState
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import com.kokannadian.companion.chat.BuildConfig as ChatBuildConfig

/**
 * The one process-wide chat session: a single [ChatController] (conversation, pending approval card,
 * avatar state) shared by every surface that shows the companion — the chat screen in [com.kokannadian.companion.app.MainActivity],
 * the overlay route [ChatActivity], and the walking home-screen overlay
 * ([com.kokannadian.companion.app.overlay.OverlayService], which observes [tools] for pending approvals and opens
 * MainActivity on tap). Turns run in [scope], so a reply or approval in flight keeps
 * going if the chat screen closes.
 *
 * Tools: the real Actions tools via `ToolRegistry(ActionTools.all(app))`; the registry owns approvals.
 * Backend: the on-device model (llama.cpp, [model]) once the user has downloaded it and it has loaded. [EchoLlmBackend]
 * only in builds without native code (`BuildConfig.CHAT_NATIVE` false); in a native build ordinary messages are held
 * until the model is loaded ([readiness], [ChatSubmitPolicy]) and Echo is never called. The crisis check runs in the
 * controller before any backend is asked.
 */
class ChatSession private constructor(
    app: Context,
) {
    /**
     * Where the get_app resume's file reads and writes run. Always [Dispatchers.IO] in the app; a var only so a
     * Robolectric test can keep the hops on the main looper (`Dispatchers.Main.immediate`) and drive them with virtual
     * time. The session is a process singleton, so a per-test constructor argument wouldn't reach it.
     */
    @VisibleForTesting
    @Volatile
    internal var io: CoroutineDispatcher = Dispatchers.IO

    // get_app's remembered request (no Context field: this is a process singleton).
    private val readyResumeOffer = { ActionTools.readyResumeOffer(app) }
    private val clearResumeOffer = { offer: ResumeOffer -> ActionTools.clearResumeOffer(app, offer) }

    /**
     * The session's main-thread scope. [startupScope]'s handler, like diskScope: an uncaught throw in one of its jobs
     * (the resting timer, a submit, a voice hop) ends only that job, silently (R14), instead of killing the process.
     * Cancellation is not a failure, so it still propagates.
     */
    val scope = startupScope(Dispatchers.Main.immediate)
    val settings = CompanionSettings(app)

    /** Trial / unlock state and the store; [submit] checks it before every user message. */
    val licensing = Licensing.get(app)

    /** Forwards to the visible activity's PermissionRequester (see [SessionPermissionRequester]). */
    val permissions = SessionPermissionRequester()

    /** Saved "Report this reply" reports: app-private `filesDir/reports`, never backed up, never sent by the app. */
    val reports = ReportsRepository(ReportStore(File(app.filesDir, "reports")), BuildConfig.VERSION_NAME, scope)

    @Volatile private var lastInputAt = SystemClock.elapsedRealtime()

    /** Time since the user last typed or answered a card (the sleepy rule's input). */
    fun msSinceLastInput(): Long = SystemClock.elapsedRealtime() - lastInputAt

    /**
     * The one registry, and so the one approval path, for every surface: the chat and the Reminders & Notes screen
     * dispatch through it, and it owns the 2-minute expiry (timers in the session scope, on elapsedRealtime). The
     * home-screen overlay observes [ToolRegistry.pendingRequests] to hold up the card (ASKING) while one is pending.
     */
    val tools = ToolRegistry(ActionTools.all(app), clock = SystemClock::elapsedRealtime, expiryScope = scope)

    /** STORE.md §6.3 flags (age, AI notice timing, crisis-card count); no message text is ever stored there. */
    val safety = SafetyPrefs.get(app)

    /** R2/R3: AI banner at the start of each session and again every 2h45m of continuous use. */
    private val onboarding = OnboardingPrefs(app)

    // R2/R3: nothing is checked or queued until the age screen, the AI notice and onboarding are done (AiNoticeGate).
    private val aiNotice =
        AiNoticeGate(AiNoticeSchedule(safety)) {
            SafetyGate.next(safety, safety.noticeAcknowledged) == SafetyStep.READY && onboarding.done
        }

    /**
     * The loaded on-device engine (llama.cpp); null until [model] has loaded it (and again if it fails or is unloaded).
     * Used by the crisis second check, which treats null or not-loaded as "show the card".
     */
    @Volatile var localEngine: LlmEngine? = null

    /**
     * The native llama.cpp bridge is compiled into this build: `BuildConfig.CHAT_NATIVE` from the chat module (on for
     * every release build, see chat/build.gradle.kts). A compile-time constant, so reading it never loads the library
     * (the UI reads [backendKind] and [readiness] on the main thread). [nativeOverrideForTests] replaces it in tests.
     */
    val nativeCompiledIn: Boolean = nativeOverrideForTests ?: ChatBuildConfig.CHAT_NATIVE

    /**
     * [LocalLlmBackend] once the model is ready. Echo is the fallback only when [nativeCompiledIn] is false; in a native
     * build there is no fallback and an unloaded model throws (ChatController answers with an honest "can't reply yet").
     */
    private val backend = SwitchableLlmBackend(EchoLlmBackend(), fallbackAllowed = !nativeCompiledIn)

    /** Per-reply timings for TEST_APK 10g ([LlmTimingLog]: numbers only, app-private). */
    private val timings = LlmTimingLog(File(app.filesDir, LlmTimingLog.FILE_NAME))

    /** The llama.cpp bridge. Its library is loaded only off the main thread ([model]'s start / download). */
    private val llama = LlamaCppEngine()

    /**
     * Which backend the AI notice banner and the onboarding Privacy page may describe. On-device wording when the model
     * answers now or will answer once downloaded (native bridge in the build: every release build); the placeholder
     * wording only in builds without it, where Echo is the only backend. See [ChatBackendKind] for the decision.
     * Based on the compile-time [nativeCompiledIn], so no library load is needed for the copy.
     */
    val backendKind: ChatBackendKind
        get() = ChatBackendKind.of(nativeCompiledIn = nativeCompiledIn, localModelActive = backend.isLocal)

    /** Who may answer right now ([ChatReadiness]); NOT_READY holds ordinary messages ([submit], [ChatSubmitPolicy]). */
    fun readinessNow(): ChatReadiness = ChatReadiness.of(nativeCompiledIn = nativeCompiledIn, localModelActive = backend.isLocal)

    /**
     * First-run model setup: nothing is downloaded until the user approves the size / Wi-Fi prompt in the chat. The
     * GGUF goes to app-private `noBackupFilesDir/models` (never bundled, never backed up). Builds without the native
     * bridge report [ModelState.Unavailable] and keep Echo, without ever loading the library ([nativeCompiledIn] is
     * checked first). It starts in [ModelState.Checking] until [ModelSetup.start] (on Dispatchers.IO) has looked.
     */
    val model: ModelSetup =
        llama.let { engine ->
            ModelSetup(
                dir = File(app.noBackupFilesDir, "models"),
                engine = engine,
                // Only called from start / download / unload, which run on Dispatchers.IO (never the UI's prompt()).
                engineAvailable = { nativeCompiledIn && engine.isAvailable },
                downloader = ModelDownloader(userAgent = ModelDownloader.userAgent(BuildConfig.VERSION_NAME)),
                onReady = { e, spec ->
                    localEngine = e
                    // Timing only (TEST_APK 10g): numbers in an app-private file, no logcat (R14), never sent anywhere.
                    backend.useLocal(spec.id, LocalLlmBackend(e, spec.template, log = timings::append))
                },
                onUnavailable = {
                    backend.useFallback()
                    localEngine = null
                },
                initialState = ModelState.Checking,
                // StorageCheck: what's left to download + 10% of the volume (500 MB to 2 GB) must be free in the model folder,
                // and StorageManager.allocateBytes must make it so before each attempt (ModelStorage).
                freeBytes = { dir -> ModelStorage.allocatableBytes(app, dir) },
                volumeBytes = ModelStorage::volumeBytes,
                reserveBytes = { dir, needed -> ModelStorage.reserve(app, dir, needed) },
                // RamPolicy: can't-run before any download prompt, and the context length at load.
                memory = { deviceMemory(app) },
                // LoadMarker: an update gets a fresh crash count (the new version may not crash while loading). Keyed on
                // versionCode AND versionName ("0.0.1+<sha>"): every test APK so far is versionCode 1, so the code alone
                // never changed and a count from an older build carried over to the new one.
                appVersionCode = loadMarkerBuildId(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME),
            )
        }

    /**
     * Trim memory ([ModelSetup.onTrimMemory]): at RUNNING_CRITICAL and COMPLETE the model is released before the system
     * kills the app for it. The chat falls back (not ready) and the card offers Try again. Registered on the application
     * context for the process's life, like the session itself.
     */
    private val trimMemory =
        object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (ModelSetup.unloadsOnTrim(level)) scope.launch(Dispatchers.IO) { model.onTrimMemory(level) }
            }

            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            @Suppress("OVERRIDE_DEPRECATION")
            override fun onLowMemory() = Unit
        }.also { app.registerComponentCallbacks(it) }

    /**
     * [readinessNow] as state for the UI's "getting ready" card and send hint. [model]'s state changes after onReady /
     * onUnavailable have switched the backend, so mapping it is in step with [backend].
     */
    val readiness: StateFlow<ChatReadiness> =
        model.state.map { readinessNow() }.stateIn(scope, SharingStarted.Eagerly, readinessNow())

    /** "Not now" on the model prompt: hidden until the app process restarts (it is asked again next time). */
    val modelPromptDismissed = MutableStateFlow(false)

    /**
     * A push-to-talk transcript held because the model isn't ready (PushToTalkSession): the chat screen moves it into
     * the input box, like its own spoken messages, so nothing said is lost. Never sent on its own.
     */
    val heldSpoken = MutableStateFlow<String?>(null)

    /** The user tapped Download on the size / Wi-Fi prompt. Runs in the session scope so it survives the screen. */
    fun downloadModel(approved: ApprovedModelDownload) = scope.launch(Dispatchers.IO) { model.download(approved) }

    /** Cancel on the download card: stops the download and deletes its partial file ([ModelSetup.cancelDownload]). */
    fun cancelModelDownload() = model.cancelDownload()

    /** "Try again" after a load failure (the file is already here). */
    fun retryModelLoad() = scope.launch(Dispatchers.IO) { model.retryLoad() }

    private fun deviceMemory(app: Context): DeviceMemory? {
        val am = app.getSystemService(ActivityManager::class.java) ?: return null
        val info = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return DeviceMemory(info.totalMem, info.availMem, am.isLowRamDevice, info.lowMemory)
    }

    private fun isConfirmedAdult(): Boolean = AgeGate.isConfirmedAdult(safety)

    /** Live adult status from [SafetyPrefs]; updates at runtime without a restart if the age flags change. */
    private val adultStatus = MutableStateFlow(isConfirmedAdult())

    @Suppress("unused") // held for the process singleton's life so SharedPreferences keeps the weak listener
    private val adultStatusListener =
        SharedPreferences
            .OnSharedPreferenceChangeListener { _, key ->
                if (key == null || key == SafetyPrefs.K_ADULT || key == SafetyPrefs.K_UNDER_AGE) {
                    adultStatus.value = isConfirmedAdult()
                }
            }.also {
                app.getSharedPreferences(SafetyPrefs.FILE, Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(it)
            }

    /** Mirrors the opt-in flirting toggle for [ChatController]'s scripted lines (off until settings load). */
    @Volatile private var flirtingOn = false

    val controller =
        ChatController(
            // One monotonic clock for approval expiry in both (changing the phone's time can't stretch the 2 minutes).
            // The registry owns approval expiry: its timers run in the session scope on elapsedRealtime.
            tools = tools,
            backend = backend,
            // Falls back to the built-in PG-13 prompt if the asset can't be read, so the session can't fail to start here.
            systemPrompt = PersonaPrompt.loadOrFallback(app, CompanionRoster.default, confirmedAdult = isConfirmedAdult()),
            flirting = { flirtingOn && isConfirmedAdult() },
            confirmedAdult = { isConfirmedAdult() },
            // ASKING while an approval is pending comes from the registry inside the controller. While the home-screen
            // overlay is showing her, sleepy is SLEEPY_OVERLAY (OverlayHooks.overlayVisible, reported by OverlayService).
            restingState = {
                restingState(msSinceLastInput(), AvatarClock.hourOfDay(), overlayVisible = OverlayHooks.isOverlayVisible())
            },
            permissionRequester = permissions,
            clock = SystemClock::elapsedRealtime,
            expiryScope = scope, // observes the registry's expiries: the card goes away even with no chat screen open
            onCrisisCard = { safety.increment() }, // R13: a count only
            // R9b: the on-device model answers yes/no on borderline hits; with no model loaded it escalates (fails closed).
            crisisSecondCheck = LlmYesNoCrisisCheck.onDevice(engine = { localEngine }),
            toolResultDisplay = { r -> ToolCopy.result(app.resources, r) },
            approvalSummaryDisplay = { req -> ToolCopy.summary(app.resources, req) },
            permissionPromptDisplay = { permission, stillOff ->
                if (permission == CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS) {
                    ToolCopy.remindersChannelPrompt(app.resources, stillOff)
                } else {
                    null
                }
            },
        )

    /**
     * Settings DataStore, CompanionNameMirror and [PersonaPrompt.load] run here, not on [scope] (Main).
     * Eager [stateIn] of those flows on Main.immediate was part of the DP-03 main-thread stall
     * (DataStore init contended with reminder-store startup).
     *
     * [startupScope]: a throw in one of these startup jobs (settings flow, migrations, PersonaPrompt.load,
     * CompanionNameMirror.write, model.start) ends that job and is dropped (no logging, STORE.md §6.3 R14); the app
     * keeps running on what it already has (the default companion and prompt, the stateIn defaults, the model left in
     * its not-ready state).
     */
    private val diskScope = startupScope(Dispatchers.IO)

    /**
     * The selected companion with its name, style and flirting setting. [ActiveCompanion.profile]'s voiceHint is
     * what Voice should use (unknown or blank = the default voice).
     */
    val active: StateFlow<ActiveCompanion> =
        settings.active.stateIn(
            diskScope,
            SharingStarted.Eagerly,
            ActiveCompanion(
                CompanionRoster.default,
                CompanionRoster.default.defaultName,
                CompanionRoster.default.defaultStyle,
                flirting = false,
            ),
        )

    val companionName: StateFlow<String> =
        settings.companionName.stateIn(diskScope, SharingStarted.Eagerly, PersonaPrompt.DEFAULT_COMPANION_NAME)

    init {
        // The reminder notification's subText names the active companion (EU-AI-OUTPUT-MARKING-SPEC E1). It reads the
        // name from CompanionNameMirror itself (reminders fire in fresh processes), so keep that copy in step with the
        // saved selection. This is the settings flow, not the stateIn above, so the placeholder default is never written.
        // Write is SharedPreferences I/O: keep it off the main thread.
        // collectEach: a failing write (e.g. SharedPreferences not available yet) skips that name, not the mirror.
        diskScope.launch { settings.companionName.collectEach { CompanionNameMirror.write(app, it) } }
        diskScope.launch { model.start() } // loads an already-downloaded model; never downloads by itself
        diskScope.launch {
            settings.migrateLegacyName()
            settings.migrateLegacyStyle()
        }
        diskScope.launch {
            var lastId: String? = null
            var lastAdult: Boolean? = null
            combine(settings.active, adultStatus) { a, adult -> a to adult }.collectEach { (a, adult) ->
                val effectiveFlirting = adult && a.flirting
                flirtingOn = effectiveFlirting
                // A failing load (missing or unreadable persona asset) gets the in-code prompt with the same safety rules.
                val prompt =
                    PersonaPrompt.orFallback(a.profile, confirmedAdult = adult) {
                        PersonaPrompt.load(
                            app,
                            a.profile,
                            a.name,
                            a.style,
                            effectiveFlirting,
                            deviceLanguage = Locale.getDefault().language,
                            confirmedAdult = adult,
                        )
                    }
                val adultChanged = lastAdult != null && lastAdult != adult
                // Another companion starts fresh (ChatController.switchCompanion: nothing of the previous one reaches its
                // prompt); a rename or a style or flirting change keeps the history. Only a real change of companion
                // (not the first load) adds the divider note. A change of adult status resets the model history too
                // (ChatController.updateAdultStatus), so no earlier flirty context carries on.
                val note = if (lastId != null && lastId != a.profile.id) app.getString(R.string.companion_switched_note, a.name) else null
                withContext(Dispatchers.Main.immediate) {
                    if (adultChanged) {
                        controller.updateAdultStatus(prompt, note, companionId = a.profile.id)
                    } else {
                        controller.switchCompanion(prompt, note, companionId = a.profile.id)
                    }
                }
                lastId = a.profile.id
                lastAdult = adult
            }
        }
        // get_app resume when the app process comes to the foreground through any screen (not only the chat ones).
        scope.launch {
            ProcessLifecycleOwner.get().lifecycle.addObserver(
                LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_START) offerPendingResume() },
            )
        }
        scope.launch {
            while (true) {
                delay(RESTING_CHECK_MS)
                controller.refreshResting() // IDLE -> SLEEPY after a long pause or at night
                if (aiNotice.checkReminderOnly() == AiNoticeSchedule.Due.REMINDER) showAiNotice() // R3
            }
        }
    }

    /**
     * WAVE, then resting. Called each time a chat surface opens. While a first-run screen is up (age, AI notice,
     * onboarding) it does nothing, so an overlay tap can't queue a banner behind them; ChatScreen greets once it appears.
     */
    fun greet() =
        scope.launch {
            if (!aiNotice.ready) return@launch
            checkAiNotice()
            controller.greet()
        }

    /** The R2/R3 banner, worded for the current [backendKind] (placeholder only in builds without the native model). */
    private fun showAiNotice() = controller.showAiNotice(ComplianceCopy.aiNoticeBanner(backendKind, Locale.getDefault().language))

    /** R2 (session start) / R3 (every 2h45m): show the system banner when due; a new session also ends R10's support mode. */
    private fun checkAiNotice() {
        when (aiNotice.check()) {
            AiNoticeSchedule.Due.SESSION_START -> {
                controller.startNewSession()
                showAiNotice()
            }
            AiNoticeSchedule.Due.REMINDER -> showAiNotice()
            AiNoticeSchedule.Due.NONE -> Unit
        }
    }

    /** Sends [submit] is still deciding; a second Send of the same text then is the same tap ([InFlightSends]). */
    private val inFlight = InFlightSends()

    /** The one Send held while a reply is in progress ([submit] with holdWhileBusy); see [HeldSend]. */
    private val heldSend = HeldSend(controller.state.map { it.busy })

    /**
     * A message the user typed or spoke. [ChatSubmitPolicy] decides: [SendGate.Decision.SEND] counts it once and sends
     * it; [SendGate.Decision.PAYWALL] sends and counts nothing; [SendGate.Decision.MODEL_NOT_READY] (native build, model
     * not loaded) sends and counts nothing, so Echo never answers and the caller keeps the text. [onDecision] runs on
     * the main thread before the reply. A message the on-device crisis check flags (R9) always goes through, even while
     * the model isn't ready, and is never counted (R10).
     */
    fun submit(
        text: String,
        holdWhileBusy: Boolean = false,
        onDecision: (SendGate.Decision) -> Unit,
    ) {
        // A double tap on Send: the box still holds the text until [onDecision] (the trial count is written first), so
        // the same text came again before the first was decided. It is one message: sent and counted once.
        if (!inFlight.start(text)) return
        val ticket = heldSend.ticket()
        scope.launch {
            var deciding = true
            try {
                val crisis = controller.isCrisis(text)
                // Send stays enabled during a reply so a crisis message can interrupt it (ChatController.send cancels the
                // generation and the word reveal). Any other typed message stays in the input box and sends by itself once
                // the reply is done (QA item 2, [HeldSend]), unless a newer Send replaced it ([onDecision] not called then).
                if (holdWhileBusy && !crisis && controller.state.value.busy && !heldSend.awaitReplyDone(ticket)) return@launch
                // K19: reminders, alarms, timers, notes and calendar typed in chat work without the model.
                val toolIntent = controller.handlesWithoutModel(text)
                val decision = ChatSubmitPolicy.decide(crisis, readinessNow(), toolIntent) { licensing.sendGate.admit(it) }
                inFlight.done(text) // decided: the same words sent again from now on are a new message
                deciding = false
                onDecision(decision)
                if (decision == SendGate.Decision.SEND) {
                    lastInputAt = SystemClock.elapsedRealtime()
                    checkAiNotice()
                    controller.send(text)
                }
            } finally {
                if (deciding) inFlight.done(text) // held and replaced, or cancelled
            }
        }
    }

    /**
     * get_app's resume (see [ResumeCoordinator]): a chat screen in front gets a **new** approval card; the home-screen
     * overlay alone gets an ASKING hint whose tap asks for that card. Nothing ever runs without the fresh Allow.
     */
    val resume =
        ResumeCoordinator(
            ready = { withContext(io) { readyResumeOffer() } },
            clear = { withContext(io) { clearResumeOffer(it) } },
            showCard = { controller.offerResume(it.tool, it.argsJson, it.appName) },
            busy = {
                val st = controller.state.value
                st.busy || st.pending != null || tools.pendingRequests.value.isNotEmpty()
            },
            chatVisible = { ChatForeground.visible.value },
            overlayVisible = { OverlayHooks.isOverlayVisible() },
        )

    /**
     * A surface noticed the app may be back (chat onResume, process ON_START, overlay visible again, a package added):
     * offer to finish a get_app request if its app is now installed. Deduped in [resume].
     */
    fun offerPendingResume() = scope.launch { resume.check() }

    /** The overlay hint was tapped: ask for the fresh card, then [then] (open the chat to show it). */
    fun acceptResumeHint(then: (cardShown: Boolean) -> Unit) = scope.launch { then(resume.accept()) }

    /** Allow ([accept]=true) or Not now on the approval card. */
    fun confirm(accept: Boolean) = input { controller.respondToConfirmation(accept) }

    fun permissionResult(
        granted: Boolean,
        backFromSettings: Boolean = false,
    ) = input { controller.onPermissionResult(granted, backFromSettings) }

    /** No Settings screen opened for the permission card: Maya says so; nothing retries. */
    fun settingsUnavailable() = input { controller.onSettingsUnavailable() }

    /** Allow on a permission card when a real requester is attached: it asks Android, then re-dispatches. */
    fun allowPermission() = input { controller.allowPermission() }

    private fun input(block: suspend () -> Unit) {
        lastInputAt = SystemClock.elapsedRealtime()
        scope.launch { block() }
    }

    companion object {
        private const val RESTING_CHECK_MS = 30_000L

        /**
         * The startup scope: [SupervisorJob] (one failed job never cancels the others) on [dispatcher], plus a
         * [CoroutineExceptionHandler] so an uncaught throw ends only that job instead of reaching the thread's
         * uncaught-exception handler and killing the process. The failure is not logged (the app logs nothing, STORE.md
         * §6.3 R14); [onFailure] is for tests. Cancellation is not a failure in coroutines, so it never reaches the
         * handler and still propagates as before.
         */
        @VisibleForTesting
        internal fun startupScope(
            dispatcher: CoroutineDispatcher,
            onFailure: (Throwable) -> Unit = {},
        ): CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher + CoroutineExceptionHandler { _, t -> onFailure(t) })

        @Volatile private var instance: ChatSession? = null

        /**
         * Tests only: replaces `BuildConfig.CHAT_NATIVE` for the next session created (null = the build's flag). Lets
         * Robolectric tests that drive the Echo flow (e.g. StoreScreenCaptureTest) run the same under verify-native.sh.
         */
        @VisibleForTesting
        @Volatile
        var nativeOverrideForTests: Boolean? = null

        fun get(context: Context): ChatSession =
            instance ?: synchronized(this) { instance ?: ChatSession(context.applicationContext).also { instance = it } }
    }
}

/**
 * The build identity [com.kokannadian.companion.chat.llm.LoadMarker] compares: versionCode in the high 32 bits, a hash
 * of versionName (which carries the git sha) in the low 32. Two builds with the same versionCode but different commits
 * get different ids, so installing a new test APK resets the "crashed while loading" count as an update should.
 */
internal fun loadMarkerBuildId(
    versionCode: Int,
    versionName: String,
): Long = (versionCode.toLong() shl 32) or (versionName.hashCode().toLong() and 0xFFFF_FFFFL)
