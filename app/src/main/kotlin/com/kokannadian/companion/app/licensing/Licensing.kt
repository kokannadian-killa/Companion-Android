package com.kokannadian.companion.app.licensing

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.licensing.AlwaysUnlockedEntitlementRepository
import com.kokannadian.companion.licensing.EntitlementRepository
import com.kokannadian.companion.licensing.android.trialEntitlementRepository
import com.kokannadian.companion.licensing.billing.BillingActivityHost
import com.kokannadian.companion.licensing.billing.BillingGateway
import com.kokannadian.companion.licensing.billing.UnlockCoordinator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Process-wide licensing wiring (same singleton style as [com.kokannadian.companion.app.chat.ChatSession]).
 *
 * - [entitlements]: the DataStore-backed trial when [BuildConfig.LICENSING_ENFORCED], otherwise always Unlocked
 *   (debug builds and `-PforceUnlocked=true` tester builds; docs/PLAY_SUBMISSION.md §6).
 * - [billing]: `FakeBillingGateway` in debug; in release `UnavailableBillingGateway`, or `PlayBillingGateway` for play
 *   builds made with `-PplayBilling=true` (from the variant's [BillingGateways]).
 */
class Licensing private constructor(
    app: Context,
) {
    // Resume sync, purchase updates and acknowledgement retries run here. An unexpected error in one of them is logged
    // and that job ends; it never takes the app down (the cached entitlement stays as it was, nothing is granted).
    private val scope = licensingScope(Dispatchers.Main.immediate) { Log.w("CompanionLicensing", "Licensing job failed", it) }

    val enforced: Boolean = BuildConfig.LICENSING_ENFORCED
    val entitlements: EntitlementRepository = entitlementsFor(enforced) { app.trialEntitlementRepository() }
    val billing: BillingGateway = BillingGateways.create { app }

    // With [scope]: a failed acknowledgement keeps being retried while the app runs, and on every store reconnect.
    val coordinator = UnlockCoordinator(billing, entitlements, retryScope = scope)
    val sendGate = SendGate(entitlements)
    private val resumeSync = ResumeSync(entitlements, coordinator)

    init {
        // A pending payment that completes (or a purchase made outside the app): re-check and grant/acknowledge.
        billing.setOnPurchasesChanged { scope.launch { coordinator.restore() } }
    }

    /** Called on every activity ON_RESUME: save trial time, then re-check the purchase with the store. */
    fun onResume() {
        scope.launch { resumeSync.run() }
    }

    /** Observer that calls [onResume] on ON_RESUME; register it in each activity's onCreate. */
    val resumeObserver: LifecycleEventObserver = resumeObserver { onResume() }

    companion object {
        @Volatile private var instance: Licensing? = null

        fun get(context: Context): Licensing =
            instance ?: synchronized(this) { instance ?: Licensing(context.applicationContext).also { instance = it } }

        /** Not enforced → always unlocked, and the trial store is never even created. */
        fun entitlementsFor(
            enforced: Boolean,
            trial: () -> EntitlementRepository,
        ): EntitlementRepository = if (enforced) trial() else AlwaysUnlockedEntitlementRepository

        /** Supervisor scope whose uncaught errors go to [onError] instead of crashing the process. */
        fun licensingScope(
            dispatcher: CoroutineDispatcher,
            onError: (Throwable) -> Unit,
        ): CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher + CoroutineExceptionHandler { _, e -> onError(e) })

        fun resumeObserver(onResume: () -> Unit) =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) onResume()
            }
    }
}

/** Runs on resume: [checkpoint][EntitlementRepository.checkpoint], then [restore][UnlockCoordinator.restore]. */
class ResumeSync(
    private val entitlements: EntitlementRepository,
    private val coordinator: UnlockCoordinator,
) {
    suspend fun run() {
        entitlements.checkpoint()
        coordinator.restore() // failures (offline, store unavailable) keep the cached entitlement
    }
}

/** The Activity a real store's purchase sheet needs. */
class ActivityBillingHost(
    override val activity: Activity,
) : BillingActivityHost
