package com.kokannadian.companion.app.startup

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.StrictMode

/**
 * Debug-only StrictMode thread policy for cold start: log disk and network work on the main thread
 * ([penaltyLog] only, never [StrictMode.ThreadPolicy.Builder.penaltyDeath]). No-op in release.
 *
 * Also installed from [com.kokannadian.companion.actions.ActionsStartup] (the earliest hook, before
 * Application.onCreate) when the process is debuggable.
 */
object DebugThreadStrictMode {
    fun installIfDebuggable(context: Context) {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        install()
    }

    fun install() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy
                .Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build(),
        )
    }
}
