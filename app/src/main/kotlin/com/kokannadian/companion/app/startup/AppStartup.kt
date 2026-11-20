package com.kokannadian.companion.app.startup

import android.content.Context
import android.os.Looper
import androidx.annotation.VisibleForTesting
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.overlay.OverlayController
import kotlinx.coroutines.CancellationException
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

    /**
     * [prepare], but a failure comes back as [StartupOutcome.Failed] instead of killing the process (v0.0.1-be0577f
     * closed on launch with no way to see why). The cause is kept whole and shown on [StartupErrorScreen]; nothing
     * is swallowed silently. Coroutine cancellation (the activity going away) still propagates.
     */
    suspend fun prepareGuarded(
        app: Context,
        io: CoroutineDispatcher = Dispatchers.IO,
    ): StartupOutcome =
        guard("prepare") { prepare(app, io) }.fold(
            onSuccess = { StartupOutcome.Ready(it) },
            onFailure = { StartupOutcome.Failed(it) },
        )

    /**
     * Runs one startup [stage] and returns its result, or the failure wrapped in [StartupException] (which names the
     * stage and keeps the original as its cause). [CancellationException] is rethrown, never turned into a failure.
     */
    inline fun <T> guard(
        stage: String,
        block: () -> T,
    ): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(if (t is StartupException) t else StartupException(stage, t))
        }

    fun isMainThread(): Boolean = Looper.getMainLooper().thread == Thread.currentThread()
}

/** What [AppStartup.prepareGuarded] produced: the ready session, or the error to show on [StartupErrorScreen]. */
sealed interface StartupOutcome {
    data class Ready(
        val session: ChatSession,
    ) : StartupOutcome

    data class Failed(
        val error: Throwable,
    ) : StartupOutcome
}

/** A startup stage failed; [cause] is the original throwable, unchanged. */
class StartupException(
    val stage: String,
    cause: Throwable,
) : RuntimeException("Startup failed in $stage: ${cause.javaClass.name}: ${cause.message}", cause)
