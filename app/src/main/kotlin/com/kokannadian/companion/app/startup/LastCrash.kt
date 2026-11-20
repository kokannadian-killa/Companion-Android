package com.kokannadian.companion.app.startup

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.File

/**
 * Debug builds only (test APKs): keeps the stack trace of the last crash in an app-private file so the next launch can
 * show it ([StartupErrorScreen]) and a tester can copy it without adb or logcat. v0.0.1-be0577f closed on a real phone
 * at launch and nobody could see why.
 *
 * The recorder only writes the file and then hands the crash to the handler that was there before, so the app still
 * crashes exactly as it would have: nothing is caught or hidden. The file is in noBackupFilesDir (never backed up),
 * never sent anywhere, nothing goes to logcat (R14), and it is removed once shown. Release builds never install it.
 */
object LastCrash {
    const val FILE_NAME = "last-crash.txt"

    fun file(context: Context): File = File(context.noBackupFilesDir, FILE_NAME)

    fun isDebuggable(context: Context): Boolean = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Installs the recorder when the app is debuggable. Call as early as possible (Application.attachBaseContext). */
    fun installIfDebuggable(context: Context) {
        if (!isDebuggable(context)) return
        install(file(context))
    }

    /** Wraps the current default handler once (a second call is a no-op). */
    fun install(target: File) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Recorder) return
        Thread.setDefaultUncaughtExceptionHandler(Recorder(target, previous))
    }

    /** The recorded crash, removed from disk so it is shown once; null when there is none. Never throws. */
    fun take(target: File): String? =
        runCatching {
            if (!target.isFile) return null
            target.readText().also { target.delete() }.takeIf { it.isNotBlank() }
        }.getOrNull()

    class Recorder(
        private val target: File,
        private val previous: Thread.UncaughtExceptionHandler?,
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(
            thread: Thread,
            error: Throwable,
        ) {
            runCatching {
                target.parentFile?.mkdirs()
                target.writeText("Thread: ${thread.name}\n" + startupErrorDetails(error, framesPerCause = 25))
            }
            previous?.uncaughtException(thread, error) // the crash goes on exactly as before
        }
    }
}
