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
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.actions.ActionTools
import com.kokannadian.companion.avatar.AvatarView
import com.kokannadian.companion.chat.EchoLlmBackend
import com.kokannadian.companion.chat.SimpleChatEngine
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val engine = SimpleChatEngine(EchoLlmBackend(), ToolRegistry(ActionTools.all(this)))
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { ChatScreen(engine) }
            }
        }
    }
}

@Composable
private fun ChatScreen(engine: SimpleChatEngine) {
    val scope = rememberCoroutineScope()
    val lines = remember { mutableStateListOf("Hi! I'm your Companion (M0 skeleton).") }
    var input by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf(AvatarState.IDLE) }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AvatarView(avatar)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(lines) { Text(it, Modifier.padding(vertical = 4.dp)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Say something") })
            Button(
                onClick = {
                    val text = input.trim()
                    if (text.isEmpty()) return@Button
                    input = ""
                    lines += "You: $text"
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
        Text(
            BuildInfo.aboutLine(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TIME),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
