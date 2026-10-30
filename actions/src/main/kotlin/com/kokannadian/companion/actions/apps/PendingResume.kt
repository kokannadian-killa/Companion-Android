package com.kokannadian.companion.actions.apps

import android.content.Context
import androidx.core.content.edit
import com.kokannadian.companion.actions.platform.AppCatalog
import com.kokannadian.companion.core.tools.GetApp
import org.json.JSONObject
import java.time.Clock

/**
 * The request get_app interrupted (e.g. "open Spotify" when Spotify wasn't installed), remembered after the user
 * allowed the Play Store page so Maya can offer to finish it once the app is installed.
 *
 * @param tool the original tool ([GetApp.RESUMABLE]); [argsJson] its exact args.
 * @param packageName the app to wait for; null when get_app only searched the Play Store (then [appName] is matched
 *   against the launcher apps instead).
 * @param savedAtEpochMillis wall-clock time it was saved (the 30-minute window survives a process restart).
 */
data class PendingResume(
    val tool: String,
    val argsJson: String,
    val appName: String,
    val packageName: String?,
    val savedAtEpochMillis: Long,
)

/** At most one remembered request (the newest wins). App-private; holds only the tool name, its args and the app. */
interface PendingResumeStore {
    fun get(): PendingResume?

    fun put(resume: PendingResume)

    fun clear()
}

class InMemoryPendingResumeStore : PendingResumeStore {
    private var value: PendingResume? = null

    @Synchronized override fun get() = value

    @Synchronized override fun put(resume: PendingResume) {
        value = resume
    }

    @Synchronized override fun clear() {
        value = null
    }
}

/** App-private SharedPreferences `companion_get_app`, one JSON value. */
class PrefsPendingResumeStore(
    context: Context,
) : PendingResumeStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun get(): PendingResume? =
        prefs.getString(KEY, null)?.let { raw ->
            runCatching {
                val o = JSONObject(raw)
                PendingResume(
                    tool = o.getString("tool"),
                    argsJson = o.getString("args"),
                    appName = o.getString("app"),
                    packageName = o.optString("package").ifBlank { null },
                    savedAtEpochMillis = o.getLong("saved_at"),
                )
            }.getOrNull()
        }

    override fun put(resume: PendingResume) {
        val o =
            JSONObject()
                .put("tool", resume.tool)
                .put("args", resume.argsJson)
                .put("app", resume.appName)
                .put("package", resume.packageName ?: "")
                .put("saved_at", resume.savedAtEpochMillis)
        prefs.edit { putString(KEY, o.toString()) }
    }

    override fun clear() {
        prefs.edit { remove(KEY) }
    }

    internal companion object {
        const val PREFS = "companion_get_app"
        const val KEY = "pending_resume"
    }
}

/**
 * Decides when Maya may offer to finish a remembered request: only while it is fresh (< [GetApp.RESUME_TTL_MILLIS])
 * and the app it waited for is now installed. It never runs anything: the app asks the chat for a **new** approval
 * card ([com.kokannadian.companion.core.tools.ToolRegistry.requestApproval]), since the original 2-minute approval is
 * long gone, and then calls [clear] (so it is offered once; deny, success and expiry of that card need nothing more).
 */
class AppResume(
    private val store: PendingResumeStore,
    private val catalog: AppCatalog,
    private val clock: Clock,
) {
    /** Remember [resume] (replaces any older one). */
    @Synchronized
    fun remember(resume: PendingResume) = store.put(resume)

    /** The remembered request if it may be offered now; expired ones are cleared here. Doesn't clear a ready one. */
    fun ready(): PendingResume? {
        val p = store.get() ?: return null
        val age = clock.millis() - p.savedAtEpochMillis
        if (age < 0 || age >= GetApp.RESUME_TTL_MILLIS || p.tool !in GetApp.RESUMABLE) {
            store.clear()
            return null
        }
        return if (installed(p)) p else null
    }

    @Synchronized
    fun clear() = store.clear()

    /**
     * Clear the remembered request only if it is still the one that was offered (same tool, args and saved time), so a
     * newer get_app request remembered while that card was being shown is kept. @return whether it was cleared.
     */
    @Synchronized
    fun clearIfSame(
        tool: String,
        argsJson: String,
        savedAtEpochMillis: Long,
    ): Boolean {
        val p = store.get() ?: return false
        if (p.tool != tool || p.argsJson != argsJson || p.savedAtEpochMillis != savedAtEpochMillis) return false
        store.clear()
        return true
    }

    private fun installed(p: PendingResume): Boolean =
        runCatching {
            if (p.packageName != null) {
                catalog.isInstalled(p.packageName)
            } else {
                AppMatcher.match(p.appName, catalog.launchableApps()) is AppMatcher.Match.Found
            }
        }.getOrDefault(false)
}
