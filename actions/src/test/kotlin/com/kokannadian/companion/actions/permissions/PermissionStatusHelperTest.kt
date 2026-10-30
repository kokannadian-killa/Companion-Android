package com.kokannadian.companion.actions.permissions

import com.kokannadian.companion.actions.FakePermissions
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Per-API-level rules for the two onboarding steps (TEST_APK steps 6–7, 12, 52 and 65). */
class PermissionStatusHelperTest {
    @Test fun stepsExistOnlyWhereAndroidHasThePermission() {
        assertFalse(PermissionRules.hasNotificationStep(32))
        assertTrue(PermissionRules.hasNotificationStep(33))
        assertFalse(PermissionRules.hasExactAlarmStep(30))
        assertTrue(PermissionRules.hasExactAlarmStep(31))
    }

    @Test fun notificationsPerApiLevel() {
        assertEquals(PermissionStatus.NOT_REQUIRED, PermissionRules.notifications(30, runtimeGranted = true, enabledInSettings = true))
        assertEquals(PermissionStatus.DENIED, PermissionRules.notifications(30, runtimeGranted = true, enabledInSettings = false))
        assertEquals(PermissionStatus.DENIED, PermissionRules.notifications(34, runtimeGranted = false, enabledInSettings = true))
        assertEquals(PermissionStatus.GRANTED, PermissionRules.notifications(34, runtimeGranted = true, enabledInSettings = true))
        assertEquals(PermissionStatus.DENIED, PermissionRules.notifications(34, runtimeGranted = true, enabledInSettings = false))
    }

    @Test fun exactAlarmsPerApiLevel() {
        assertEquals(PermissionStatus.NOT_REQUIRED, PermissionRules.exactAlarms(30, canScheduleExact = false))
        assertEquals(PermissionStatus.DENIED, PermissionRules.exactAlarms(31, canScheduleExact = false))
        assertEquals(PermissionStatus.GRANTED, PermissionRules.exactAlarms(34, canScheduleExact = true))
    }

    @Test fun notificationAskRetryRules() {
        fun ask(
            sdk: Int = 34,
            granted: Boolean = false,
            enabled: Boolean = true,
            asked: Boolean = false,
            rationale: Boolean = false,
        ) = PermissionRules.notificationAsk(sdk, granted, enabled, asked, rationale)
        assertEquals(NotificationAsk.SHOW_PROMPT, ask()) // first time
        assertEquals(NotificationAsk.SHOW_PROMPT, ask(asked = true, rationale = true)) // denied once: ask again
        assertEquals(NotificationAsk.OPEN_SETTINGS, ask(asked = true, rationale = false)) // denied twice
        assertEquals(NotificationAsk.ALREADY_GRANTED, ask(granted = true))
        assertEquals(NotificationAsk.OPEN_SETTINGS, ask(granted = true, enabled = false)) // switched off in Settings
        assertEquals(NotificationAsk.NOT_REQUIRED, ask(sdk = 32))
        assertEquals(NotificationAsk.OPEN_SETTINGS, ask(sdk = 32, enabled = false))
    }

    @Test fun helperReadsTheDevice() {
        val device = FakePermissions(sdkInt = 34, postNotifications = false, exact = false)
        val helper = PermissionStatusHelper(device)
        assertEquals(PermissionSnapshot(PermissionStatus.DENIED, PermissionStatus.DENIED), helper.snapshot())
        assertFalse(helper.snapshot().allSatisfied)
        device.postNotifications = true
        device.exact = true
        assertEquals(PermissionStatus.GRANTED, helper.status(CompanionPermission.NOTIFICATIONS))
        assertEquals(PermissionStatus.GRANTED, helper.status(CompanionPermission.EXACT_ALARMS))
        assertTrue(helper.snapshot().allSatisfied)
        assertEquals(PermissionStatus.UNKNOWN, helper.status(CompanionPermission.CALENDAR))
    }

    @Test fun olderPhonesNeedNothing() {
        val helper = PermissionStatusHelper(FakePermissions(sdkInt = 30))
        assertEquals(PermissionStatus.NOT_REQUIRED, helper.notifications())
        assertEquals(PermissionStatus.NOT_REQUIRED, helper.exactAlarms())
        assertTrue(PermissionStatus.NOT_REQUIRED.isSatisfied)
        assertFalse(PermissionStatus.UNKNOWN.isSatisfied)
    }

    @Test fun blockedRemindersChannelCountsAsOffInSettingsAtEveryLevel() {
        for (sdk in listOf(26, 30, 33, 34)) {
            val h = PermissionStatusHelper(FakePermissions(sdkInt = sdk, channel = false))
            assertEquals("API $sdk", PermissionStatus.DENIED, h.notifications())
            assertEquals("API $sdk", NotificationAsk.OPEN_SETTINGS, h.notificationAsk(askedBefore = false, showRationale = false))
        }
    }

    @Test fun appSwitchOffWithChannelOnIsDeniedAndOpensSettingsAtEveryLevel() {
        for (sdk in listOf(26, 30, 33, 34)) {
            val h = PermissionStatusHelper(FakePermissions(sdkInt = sdk, enabled = false, channel = true))
            assertEquals("API $sdk", PermissionStatus.DENIED, h.notifications())
            assertEquals("API $sdk", NotificationAsk.OPEN_SETTINGS, h.notificationAsk(askedBefore = false, showRationale = false))
        }
    }
}
