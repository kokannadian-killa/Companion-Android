package com.kokannadian.companion.app.lists

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.reminders.CompanionNameMirror
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.ui.theme.CompanionTheme

/** Reminders & Notes, opened from Settings. Not exported. Lists refresh every time it comes to the front. */
class RemindersNotesActivity : ComponentActivity() {
    private val vm: RemindersNotesViewModel by viewModels { factory(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The selected companion's palette, like the chat (CompanionRoot).
            val selected by ChatSession.get(applicationContext).active.collectAsState()
            CompanionTheme(companion = selected.profile) {
                Surface(Modifier.fillMaxSize()) {
                    val ui by vm.ui.collectAsState()
                    // The saved name; until settings load, the last saved copy ("" = the generic label), never a default.
                    val companionName by ChatSession
                        .get(applicationContext)
                        .settings.companionName
                        .collectAsState(initial = CompanionNameMirror.read(applicationContext))
                    RemindersNotesScreen(
                        ui = ui,
                        onRefresh = vm::refresh,
                        onCancelReminder = vm::cancelReminder,
                        onDeleteNote = vm::deleteNote,
                        onSkipNextReminder = vm::skipNextReminder,
                        onEditReminder = vm::editReminder,
                        editTimeText = vm::editTimeText,
                        onAllow = vm::allow,
                        onNotNow = vm::notNow,
                        onDismissCard = vm::dismissCard,
                        onClose = ::finish,
                        companionName = companionName,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, RemindersNotesActivity::class.java)

        private fun factory(app: Context): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val graph = ActionsGraph.get(app)
                    RemindersNotesViewModel(
                        tools = ChatSession.get(app).tools,
                        exactAlarms = { graph.permissions.canScheduleExactAlarms() },
                    )
                }
            }
    }
}
