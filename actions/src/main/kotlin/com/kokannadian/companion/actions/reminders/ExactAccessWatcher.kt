package com.kokannadian.companion.actions.reminders

import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.platform.DevicePermissions
import com.kokannadian.companion.actions.platform.ExactAlarmPromptMemory

/**
 * Keeps scheduled reminders in step with "Alarms & reminders" (SCHEDULE_EXACT_ALARM) special access on API 31+.
 *
 * - **Granted** (system sends SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED): re-arm every stored reminder, now exact.
 * - **Revoked**: Android kills the app and drops its exact alarms without telling us. The next time we run
 *   (app start, any broadcast, next set_reminder) we see the access changed and re-arm everything inexact.
 * Seeing access granted also resets the ask-once prompt, so a later revoke explains itself again.
 */
class ExactAccessWatcher(
    private val permissions: DevicePermissions,
    private val memory: ExactAlarmPromptMemory,
    private val engine: ReminderEngine,
) {
    /**
     * @param reschedule re-arm on a change (false when the caller is about to rescheduleAll() anyway, e.g. start-up).
     * @return true if access changed since we last looked.
     */
    fun check(reschedule: Boolean = true): Boolean {
        if (permissions.sdkInt < AndroidPermissionNames.API_S) return false
        val exact = permissions.canScheduleExactAlarms()
        val last = memory.lastKnownExact()
        memory.setLastKnownExact(exact)
        if (exact) memory.reset()
        if (last == null || last == exact) return false
        if (reschedule) engine.rescheduleAll()
        return true
    }

    /** The system said access changed (it only sends this on grant): always re-arm, exact where allowed. */
    fun onAccessChangedBroadcast() {
        if (!check()) engine.rescheduleAll()
    }
}
