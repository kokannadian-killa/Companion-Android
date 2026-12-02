package com.kokannadian.companion.app.permissions

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.ui.theme.CompanionTheme

/**
 * Re-entry point for granting permissions later, until the app has a settings screen. Reachable from the system:
 * App info's settings gear (APPLICATION_PREFERENCES) and the app's notification settings (NOTIFICATION_PREFERENCES).
 * In-app, start it with [intent]: Settings > Permissions does.
 */
class PermissionsActivity : ComponentActivity() {
    private val permissions = ActivityPermissionRequester(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The selected companion's palette, like the chat (CompanionRoot).
            val selected by ChatSession.get(this@PermissionsActivity).active.collectAsState()
            CompanionTheme(companion = selected.profile) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                    ) {
                        val name by ChatSession.get(this@PermissionsActivity).companionName.collectAsState()
                        PermissionsSection(permissions, companionName = name)
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = ::finish, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                    }
                }
            }
        }
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, PermissionsActivity::class.java)
    }
}
