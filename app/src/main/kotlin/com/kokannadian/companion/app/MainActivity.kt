package com.kokannadian.companion.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.actions.ActionTools
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.onboarding.OnboardingScreen
import com.kokannadian.companion.app.onboarding.StubPermissionRequester
import com.kokannadian.companion.app.ui.theme.BubbleSender
import com.kokannadian.companion.app.ui.theme.ChatBubble
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.avatar.AvatarView
import com.kokannadian.companion.chat.EchoLlmBackend
import com.kokannadian.companion.chat.SimpleChatEngine
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // shows the face-icon splash, then switches to Theme.Companion
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val onboarding = OnboardingPrefs(this)
        val engine = SimpleChatEngine(EchoLlmBackend(), ToolRegistry(ActionTools.all(this)))
        setContent {
            CompanionTheme {
                Surface(Modifier.fillMaxSize()) {
                    var onboarded by remember { mutableStateOf(onboarding.done) }
                    if (onboarded) {
                        ChatScreen(engine)
                    } else {
                        // TODO(:actions): swap the stub for the real PermissionRequester.
                        OnboardingScreen(StubPermissionRequester()) {
                            onboarding.done = true
                            onboarded = true
                        }
                    }
                }
            }
        }
    }
}

private const val USER_PREFIX = "You: "

@Composable
private fun ChatScreen(engine: SimpleChatEngine) {
    val scope = rememberCoroutineScope()
    val lines = remember { mutableStateListOf("Hi! I'm your Companion (M0 skeleton).") }
    var input by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf(AvatarState.IDLE) }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AvatarView(avatar)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(lines) { line ->
                val fromUser = line.startsWith(USER_PREFIX)
                ChatBubble(
                    text = if (fromUser) line.removePrefix(USER_PREFIX) else line,
                    sender = if (fromUser) BubbleSender.USER else BubbleSender.COMPANION,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Say something") })
            Button(
                onClick = {
                    val text = input.trim()
                    if (text.isEmpty()) return@Button
                    input = ""
                    lines += "$USER_PREFIX$text"
                    scope.launch {
                        avatar = AvatarState.THINKING
                        val reply = engine.send(text)
                        avatar = AvatarState.TALKING
                        lines += reply
                        kotlinx.coroutines.delay(1200)
                        avatar = AvatarState.IDLE
                    }
                },
                modifier = Modifier.padding(start = 8.dp),
            ) { Text("Send") }
        }
        // About line: low-emphasis, CompanionTheme colors/typography (MaterialTheme here = CompanionTheme's values).
        Text(
            BuildInfo.aboutLine(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TIME),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
