package com.kokannadian.companion.app.startup

import android.content.Context
import android.os.Looper
import androidx.annotation.VisibleForTesting
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.overlay.OverlayController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cold-start work that used to run inside [com.kokannadian.companion.app.MainActivity.onCreate] on the
 * main thread (ChatSession construction: DataStore, ToolRegistry / ActionTools, PersonaPrompt, prefs).
 * That path blocked first composition for ~12s on a slow emulator (QA DP-03).
 *
 * Always hops to [io] first and refuses the main thread, so a caller on Main only waits for the
 * coroutine, not for the disk work itself (the splash stays up until this returns).
 */
object AppStartup {
    @VisibleForTesting
    internal var sessionFactory: (Context) -> ChatSession = { ChatSession.get(it) }

    /**
     * Build the process [ChatSession] (and start the opt-in overlay if it was on) off the main thread.
     * Safe to call from Main: the heavy work runs on [io].
     */
    suspend fun prepare(
        app: Context,
        io: CoroutineDispatcher = Dispatchers.IO,
    ): ChatSession =
        withContext(io) {
            check(!isMainThread()) { "AppStartup.prepare must not run ChatSession construction on the main thread" }
            val session = sessionFactory(app.applicationContext)
            OverlayController(app.applicationContext).onAppOpened()
            session
        }

    fun isMainThread(): Boolean = Looper.getMainLooper().thread == Thread.currentThread()
}
