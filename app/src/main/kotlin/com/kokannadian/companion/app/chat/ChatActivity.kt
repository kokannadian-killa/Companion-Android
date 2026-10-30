package com.kokannadian.companion.app.chat

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kokannadian.companion.app.CompanionRoot

/**
 * Non-exported chat route used by the home-screen overlay: start it with [ChatLauncher.openChat].
 * Same UI as the launcher activity (onboarding first if needed, then chat) on the shared [ChatSession].
 */
class ChatActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CompanionRoot() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ChatSession.get(this).greet() // tapped the overlay again while chat was open: wave hello
    }
}
