package com.kokannadian.companion.app.chat

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import com.kokannadian.companion.app.CompanionRoot
import com.kokannadian.companion.app.licensing.Licensing
import com.kokannadian.companion.app.overlay.ChatForeground
import com.kokannadian.companion.app.permissions.ActivityPermissionRequester
import com.kokannadian.companion.core.permissions.PermissionRequester

/**
 * Non-exported chat route used by the home-screen overlay: start it with [ChatLauncher.openChat].
 * Same UI as the launcher activity (onboarding first if needed, then chat) on the shared [ChatSession].
 */
class ChatActivity : ComponentActivity() {
    /** The real requester, same as MainActivity: a field, so its ActivityResult launchers register before STARTED. */
    @VisibleForTesting
    internal val permissionRequester: PermissionRequester = ActivityPermissionRequester(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ChatSession.get(this).permissions.attach(permissionRequester)
        lifecycle.addObserver(Licensing.get(this).resumeObserver) // ON_RESUME: trial checkpoint + purchase restore
        setContent { CompanionRoot(permissionRequester) }
    }

    override fun onStart() {
        super.onStart()
        ChatForeground.onStart()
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

    override fun onDestroy() {
        ChatSession.get(this).permissions.detach(permissionRequester)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ChatSession.get(this).greet() // tapped the overlay again while chat was open: wave hello
    }
}
