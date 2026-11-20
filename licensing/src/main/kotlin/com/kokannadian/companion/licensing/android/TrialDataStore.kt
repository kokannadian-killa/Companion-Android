package com.kokannadian.companion.licensing.android

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.kokannadian.companion.licensing.TrialClock
import com.kokannadian.companion.licensing.TrialEntitlementRepository

/**
 * The app-wide trial/entitlement store (file `licensing.preferences_pb`). Use one instance per process. A damaged file is
 * replaced by an empty one ([TrialEntitlementRepository.corruptionHandler]) instead of failing at every launch.
 */
val Context.licensingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "licensing",
    corruptionHandler = TrialEntitlementRepository.corruptionHandler(),
)

/** Repository over [licensingDataStore] with the real clocks and the default limits; store errors are logged. */
fun Context.trialEntitlementRepository(): TrialEntitlementRepository =
    TrialEntitlementRepository(
        applicationContext.licensingDataStore,
        AndroidTrialClock(applicationContext),
        onStoreError = { Log.w(LOG_TAG, "Licensing store write failed; keeping the stored state", it) },
    )

private const val LOG_TAG = "CompanionLicensing"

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
