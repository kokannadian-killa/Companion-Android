package com.kokannadian.companion.app.overlay

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import com.kokannadian.companion.BuildConfig

/**
 * The opt-in toggle's logic. Off by default. Turning it on needs "Display over other apps": if that isn't granted the
 * UI explains the feature and opens the system page, and [onResume] finishes the job once the user comes back with it
 * granted. The service is never started at boot; v1 starts it only from the app ([onAppOpened]), so after a reboot or
 * a kill Maya stays off the home screen until the app is opened again.
 */
class OverlayController(
    private val context: Context,
    private val prefs: OverlayPrefs = OverlayPrefs(context),
    private val canDraw: () -> Boolean = { Settings.canDrawOverlays(context) },
    private val service: OverlayServiceStarter = OverlayServiceStarter.Default(context),
) {
    /** Toggle state shown in the UI: on only if the user chose it AND the permission is granted. */
    fun isOn(): Boolean = OVERLAY_AVAILABLE && prefs.enabled && canDraw()

    /** Whether the toggle should show at all (BuildConfig.OVERLAY_ENABLED). */
    val available: Boolean get() = OVERLAY_AVAILABLE

    sealed interface Result {
        /** Now on and the service started. */
        data object Started : Result

        /** Now off and the service stopped. */
        data object Stopped : Result

        /** Needs "Display over other apps": open [intent]; the choice is remembered and finished in [onResume]. */
        data class NeedsPermission(
            val intent: Intent,
        ) : Result
    }

    fun setEnabled(on: Boolean): Result {
        if (!on || !OVERLAY_AVAILABLE) {
            prefs.enabled = false
            prefs.pendingGrant = false
            service.stop()
            return Result.Stopped
        }
        if (canDraw()) {
            prefs.enabled = true
            service.start()
            return Result.Started
        }
        prefs.pendingGrant = true
        return Result.NeedsPermission(permissionIntent(context))
    }

    /**
     * Back from Settings (or any resume): re-check canDrawOverlays. A pending turn-on completes if it was granted;
     * if the permission was revoked the toggle drops to off. Returns the new toggle state.
     */
    fun onResume(): Boolean {
        val granted = canDraw()
        if (prefs.pendingGrant && granted) {
            prefs.enabled = true
            service.start()
        }
        prefs.pendingGrant = false
        if (prefs.enabled && !granted) {
            prefs.enabled = false
            service.stop()
        }
        return isOn()
    }

    /** App opened: start Maya if the user turned her on and the permission is still there. */
    fun onAppOpened() {
        if (!OVERLAY_AVAILABLE) return
        if (prefs.enabled && canDraw()) service.start()
        if (prefs.enabled && !canDraw()) prefs.enabled = false
    }

    companion object {
        val OVERLAY_AVAILABLE: Boolean = BuildConfig.OVERLAY_ENABLED

        fun permissionIntent(context: Context): Intent =
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())
    }
}

/** Starts/stops [OverlayService]; an interface so the toggle logic is tested without a service. */
interface OverlayServiceStarter {
    fun start()

    fun stop()

    class Default(
        private val context: Context,
    ) : OverlayServiceStarter {
        override fun start() {
            OverlayService.start(context) // false = Android refused the start; already logged, the overlay stays off
        }

        override fun stop() = OverlayService.stop(context)
    }
}
