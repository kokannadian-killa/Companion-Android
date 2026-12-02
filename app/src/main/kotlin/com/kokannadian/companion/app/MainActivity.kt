package com.kokannadian.companion.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kokannadian.companion.app.chat.ChatScreen
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.chat.ChatViewModel
import com.kokannadian.companion.app.launcher.LauncherIconPrompt
import com.kokannadian.companion.app.licensing.Licensing
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.onboarding.OnboardingScreen
import com.kokannadian.companion.app.overlay.ChatForeground
import com.kokannadian.companion.app.permissions.ActivityPermissionRequester
import com.kokannadian.companion.app.safety.AgeScreen
import com.kokannadian.companion.app.safety.OnboardingNoticeScreen
import com.kokannadian.companion.app.safety.SafetyGate
import com.kokannadian.companion.app.safety.SafetyStep
import com.kokannadian.companion.app.safety.UnderAgeScreen
import com.kokannadian.companion.app.startup.AppStartup
import com.kokannadian.companion.app.startup.DebugThreadStrictMode
import com.kokannadian.companion.app.startup.LastCrash
import com.kokannadian.companion.app.startup.StartupErrorScreen
import com.kokannadian.companion.app.startup.StartupOutcome
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.core.permissions.PermissionRequester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    /**
     * Built as a field so any ActivityResult launcher it registers does so before STARTED.
     */
    private val permissionRequester: PermissionRequester = ActivityPermissionRequester(this)

    /** False until [AppStartup.prepare] finishes off the main thread; the splash stays up until then. */
    private val sessionReady = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen() // shows the face-icon splash, then switches to Theme.Companion
        splash.setKeepOnScreenCondition { !sessionReady.get() }
        DebugThreadStrictMode.installIfDebuggable(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // ChatSession construction (DataStore, tools, PersonaPrompt, prefs, overlay start) is off the main
        // thread; see AppStartup. The splash covers this wait so first composition is not blocked on disk.
        lifecycleScope.launch {
            // Guarded: a startup failure shows StartupErrorScreen with the real cause instead of killing the process
            // on every launch (v0.0.1-be0577f). Cancellation still propagates.
            // Test builds: the previous run crashed. Show its recorded stack once (Copy details), then start normally.
            val lastCrash =
                if (LastCrash.isDebuggable(applicationContext)) {
                    withContext(Dispatchers.IO) { LastCrash.take(LastCrash.file(applicationContext)) }
                } else {
                    null
                }
            if (lastCrash != null) {
                sessionReady.set(true)
                setContent { StartupErrorScreen(lastCrash, onRetry = ::recreate, lastCrash = true) }
                return@launch
            }
            val started =
                when (val outcome = AppStartup.prepareGuarded(applicationContext)) {
                    is StartupOutcome.Failed -> Result.failure(outcome.error)
                    is StartupOutcome.Ready ->
                        AppStartup.guard("attach") {
                            outcome.session.permissions.attach(permissionRequester) // ChatController's permissionRequester
                            // ON_RESUME: trial checkpoint + purchase restore
                            lifecycle.addObserver(Licensing.get(this@MainActivity).resumeObserver)
                            outcome.session
                        }
                }
            val session = started.getOrNull()
            sessionUsable = session != null
            sessionReady.set(true) // the splash goes away either way
            if (session == null) {
                setContent { StartupErrorScreen(started.exceptionOrNull()!!, onRetry = ::recreate) }
                return@launch
            }
            // First ON_RESUME can run before prepare finishes; offer now if a pending get_app resume arrived.
            session.offerPendingResume()
            setContent { CompanionRoot(permissionRequester) }
        }
    }

    /** True once startup succeeded; false while starting and on [StartupErrorScreen] (no session to call into). */
    @VisibleForTesting
    @Volatile
    internal var sessionUsable = false

    override fun onStart() {
        super.onStart()
        ChatForeground.onStart() // the home-screen overlay pauses while the chat is in front
    }

    override fun onResume() {
        super.onResume()
        // Back from the Play Store with the app get_app offered installed: offer to finish the request (new card).
        // Deduped with the process ON_START and overlay triggers in ChatSession.resume.
        if (sessionUsable) ChatSession.get(this).offerPendingResume()
    }

    override fun onStop() {
        ChatForeground.onStop()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (sessionUsable) ChatSession.get(this).greet() // brought forward by tapping the overlay: wave hello
    }

    override fun onDestroy() {
        if (sessionUsable) ChatSession.get(this).permissions.detach(permissionRequester)
        super.onDestroy()
    }
}

/**
 * Age screen + AI notice (STORE.md §6.3 R5/R6), onboarding (first run only), then the chosen companion's chat
 * on the shared [ChatSession]. Used by every chat entry point.
 */
@Composable
fun CompanionRoot(permissionRequester: PermissionRequester) {
    val context = LocalContext.current
    val onboarding = remember { OnboardingPrefs(context) }
    val session = remember { ChatSession.get(context) }
    // The selected companion's palette, live: picking another companion re-themes every screen under this root.
    val selected by session.active.collectAsState()
    CompanionTheme(companion = selected.profile) {
        Surface(Modifier.fillMaxSize()) {
            // STORE.md §6.3: R6 neutral age screen (or the under-18 block), then the R5 notice, before anything else.
            var step by remember { mutableStateOf(SafetyGate.next(session.safety, session.safety.noticeAcknowledged)) }
            var onboarded by remember { mutableStateOf(onboarding.done) }
            if (step != SafetyStep.READY) {
                when (step) {
                    SafetyStep.UNDER_AGE -> UnderAgeScreen()
                    SafetyStep.AGE_SCREEN ->
                        AgeScreen(session.safety) { step = SafetyGate.next(session.safety, session.safety.noticeAcknowledged) }
                    else ->
                        OnboardingNoticeScreen {
                            session.safety.noticeAcknowledged = true
                            step = SafetyGate.next(session.safety, true)
                        }
                }
            } else if (onboarded) {
                // Created only after onboarding, so the WAVE greeting plays when chat first appears.
                ChatScreen(viewModel<ChatViewModel>())
            } else {
                val name by session.companionName.collectAsState()
                val active by session.active.collectAsState()
                val names by session.settings.names.collectAsState(emptyMap())
                val scope = rememberCoroutineScope()
                OnboardingScreen(
                    permissionRequester,
                    companionName = name,
                    selectedCompanion = active.profile.id,
                    companionNames = names,
                    onSelectCompanion = { id -> scope.launch { session.settings.selectCompanion(id) } },
                    chatBackend = session.backendKind,
                ) {
                    onboarding.done = true
                    onboarded = true
                }
            }
            // Past the age screen and notice: ask before the launcher icon follows the selected companion (never silent).
            if (step == SafetyStep.READY) LauncherIconPrompt(selected.profile, selected.name)
        }
    }
}
