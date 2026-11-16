package com.kokannadian.companion.app

import android.app.Application
import com.kokannadian.companion.app.startup.DebugThreadStrictMode

/**
 * Process [Application]. Enables debug-only StrictMode thread logging. Reminder re-arm still starts
 * earlier from [com.kokannadian.companion.actions.ActionsStartup] (a ContentProvider).
 */
class CompanionApplication : Application() {
    override fun onCreate() {
        DebugThreadStrictMode.installIfDebuggable(this)
        super.onCreate()
    }
}
