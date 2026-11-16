package com.kokannadian.companion.actions

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ApplicationInfo
import android.database.Cursor
import android.net.Uri
import android.os.StrictMode

/**
 * Runs on **every process start** (Android creates manifest ContentProviders before Application.onCreate and before
 * any receiver), so reminders are re-armed after reboot, update, an exact-alarm revoke and **Force stop + reopen**
 * (Force stop clears all alarms and sends nothing). Lives in :actions so the app's Activities stay out of it.
 * The work ([ActionsGraph.ensureStarted]) is small file IO, done off the main thread; it's idempotent.
 * Not exported; it serves no data.
 */
class ActionsStartup : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext ?: return true
        // Earliest process hook (before Application.onCreate). Debug builds: log main-thread disk/network.
        if (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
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
        startupThread =
            Thread({ runCatching { ActionsGraph.get(app).ensureStarted() } }, "companion-reminders-startup").also { it.start() }
        return true
    }

    internal companion object {
        /** The last start-up run, so Robolectric tests can wait for it before resetting the graph. */
        @Volatile var startupThread: Thread? = null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
