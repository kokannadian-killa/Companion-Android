package com.kokannadian.companion.licensing.android

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.kokannadian.companion.licensing.TrialClock
import com.kokannadian.companion.licensing.TrialEntitlementRepository

/** The app-wide trial/entitlement store (file `licensing.preferences_pb`). Use one instance per process. */
val Context.licensingDataStore: DataStore<Preferences> by preferencesDataStore(name = "licensing")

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
