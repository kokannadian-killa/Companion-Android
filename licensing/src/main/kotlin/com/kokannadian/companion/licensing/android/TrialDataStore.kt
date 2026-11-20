package com.kokannadian.companion.licensing.android

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.kokannadian.companion.licensing.TrialClock
import com.kokannadian.companion.licensing.TrialEntitlementRepository

/**
 * The app-wide trial/entitlement store (file `licensing.preferences_pb`). Use one instance per process. An unreadable
 * file is replaced by an empty one ([licensingCorruptionHandler]) instead of failing every read and write at launch.
 */
val Context.licensingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "licensing",
    corruptionHandler = licensingCorruptionHandler(),
)

/**
 * For [licensingDataStore]: a [CorruptionException] replaces the file with empty preferences.
 *
 * Why empty is the conservative default: it is exactly the "keys missing" state TrialEntitlementRepository already
 * reads for a fresh install, for cleared app data, and (via its `catch { emit(emptyPreferences()) }`) for an IOException
 * on read. Missing keys mean `unlocked = false` and a trial that is not started yet, so the next checkpoint starts the
 * normal time- and message-limited trial (TrialConfig.DEFAULT); it is never an unlock and never unlimited. A paying
 * user is not locked out for good: the cached unlock is gone, but UnlockCoordinator's purchase check at start/resume
 * calls setUnlocked(true) again from the store, as after a reinstall (TrialAccounting's policy notes accept a reset on
 * cleared data). [log] gets the exception's class only, never the file's contents.
 */
fun licensingCorruptionHandler(
    log: (String) -> Unit = { Log.w(LICENSING_LOG_TAG, it) },
): ReplaceFileCorruptionHandler<Preferences> =
    ReplaceFileCorruptionHandler { e: CorruptionException ->
        log("licensing store unreadable (${e.javaClass.simpleName}); reset to the fresh-install state")
        emptyPreferences()
    }

private const val LICENSING_LOG_TAG = "CompanionLicensing"

/** Repository over [licensingDataStore] with the real clocks and the default limits. */
fun Context.trialEntitlementRepository(): TrialEntitlementRepository =
    TrialEntitlementRepository(applicationContext.licensingDataStore, AndroidTrialClock(applicationContext))

/** [TrialClock] on the device clocks. `Settings.Global.BOOT_COUNT` is API 24+, below this module's minSdk 26. */
class AndroidTrialClock(
    private val context: Context,
) : TrialClock {
    override fun wallMillis(): Long = System.currentTimeMillis()

    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int? =
        Settings.Global
            .getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
            .takeIf { it >= 0 }
}
