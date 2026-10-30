package com.kokannadian.companion.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kokannadian.companion.app.chat.ChatScreen
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.chat.ChatViewModel
import com.kokannadian.companion.app.licensing.Licensing
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.onboarding.OnboardingScreen
import com.kokannadian.companion.app.overlay.ChatForeground
import com.kokannadian.companion.app.overlay.OverlayController
import com.kokannadian.companion.app.permissions.ActivityPermissionRequester
import com.kokannadian.companion.app.safety.AgeScreen
import com.kokannadian.companion.app.safety.OnboardingNoticeScreen
import com.kokannadian.companion.app.safety.SafetyGate
import com.kokannadian.companion.app.safety.SafetyStep
import com.kokannadian.companion.app.safety.UnderAgeScreen
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.core.permissions.PermissionRequester
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /**
     * Built as a field so any ActivityResult launcher it registers does so before STARTED.
     */
    private val permissionRequester: PermissionRequester = ActivityPermissionRequester(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // shows the face-icon splash, then switches to Theme.Companion
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ChatSession.get(this).permissions.attach(permissionRequester) // ChatController's permissionRequester
        lifecycle.addObserver(Licensing.get(this).resumeObserver) // ON_RESUME: trial checkpoint + purchase restore
        setContent { CompanionRoot(permissionRequester) }
        // Opt-in overlay: started only from the app (never at boot), if the user turned it on and it's still allowed.
        OverlayController(this).onAppOpened()
    }

    override fun onStart() {
        super.onStart()
        ChatForeground.onStart() // the home-screen overlay pauses while the chat is in front
    }

    override fun onResume() {
        super.onResume()
        // Back from the Play Store with the app get_app offered installed: offer to finish the request (new card).
        // Deduped with the process ON_START and overlay triggers in ChatSession.resume.
        ChatSession.get(this).offerPendingResume()
    }

    override fun onStop() {
        ChatForeground.onStop()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ChatSession.get(this).greet() // brought forward by tapping the overlay: wave hello
    }

    override fun onDestroy() {
        ChatSession.get(this).permissions.detach(permissionRequester)
        super.onDestroy()
    }
}

/** Age screen + AI notice (STORE.md §6.3 R5/R6), onboarding (first run only), then the chosen companion's chat on the shared [ChatSession]. Used by every chat entry point. */
@Composable
fun CompanionRoot(permissionRequester: PermissionRequester) {
    val context = LocalContext.current
    val onboarding = remember { OnboardingPrefs(context) }
    val session = remember { ChatSession.get(context) }
    CompanionTheme {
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
        }
    }
}
