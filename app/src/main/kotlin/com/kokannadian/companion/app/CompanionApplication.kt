package com.kokannadian.companion.app

import android.app.Application
import android.content.Context
import com.kokannadian.companion.app.startup.DebugThreadStrictMode
import com.kokannadian.companion.app.startup.LastCrash
import com.kokannadian.companion.chat.llm.StorageCheck
import com.kokannadian.companion.voice.android.PiperVoices

/**
 * Process [Application]. Enables debug-only StrictMode thread logging, and gives Piper voice downloads the model
 * download's free-space margin ([StorageCheck.marginBytes]). Reminder re-arm still starts
 * earlier from [com.kokannadian.companion.actions.ActionsStartup] (a ContentProvider).
 */
class CompanionApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // Debug builds: record the next crash's stack for the next launch to show (runs before every ContentProvider).
        LastCrash.installIfDebuggable(this)
    }

    override fun onCreate() {
        DebugThreadStrictMode.installIfDebuggable(this)
        PiperVoices.marginBytes = StorageCheck::marginBytes
        super.onCreate()
    }
}
