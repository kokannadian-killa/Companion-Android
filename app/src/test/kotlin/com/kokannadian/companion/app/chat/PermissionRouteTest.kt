package com.kokannadian.companion.app.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionRouteTest {
    private fun route(
        p: String,
        sdk: Int,
        granted: Set<String> = emptySet(),
        exact: Boolean = false,
    ) = PermissionRoute.forPermission(p, sdk, { it in granted }, { exact }, { true })

    @Test fun exactAlarmUsesSettingsOnSPlus() {
        assertEquals(PermissionRoute.ExactAlarmSettings, route("android.permission.SCHEDULE_EXACT_ALARM", 34))
        assertEquals(PermissionRoute.AlreadyGranted, route("android.permission.SCHEDULE_EXACT_ALARM", 34, exact = true))
        assertEquals(PermissionRoute.AlreadyGranted, route("android.permission.SCHEDULE_EXACT_ALARM", 30))
    }

    @Test fun notificationsOnlyNeededOn33Plus() {
        assertEquals(PermissionRoute.AlreadyGranted, route("android.permission.POST_NOTIFICATIONS", 32))
        assertEquals(
            PermissionRoute.Runtime(listOf("android.permission.POST_NOTIFICATIONS")),
            route("android.permission.POST_NOTIFICATIONS", 35),
        )
    }

    @Test fun calendarAsksForReadAndWrite() {
        val both = listOf("android.permission.READ_CALENDAR", "android.permission.WRITE_CALENDAR")
        assertEquals(
            PermissionRoute.Runtime(both),
            route("android.permission.WRITE_CALENDAR", 35, granted = setOf("android.permission.READ_CALENDAR")),
        )
        assertEquals(PermissionRoute.AlreadyGranted, route("android.permission.READ_CALENDAR", 35, granted = both.toSet()))
    }

    @Test fun notificationsOffInSettingsOpensTheAppsNotificationSettingsAtEveryLevel() {
        val settings = "android.settings.APP_NOTIFICATION_SETTINGS"
        for (sdk in listOf(26, 30, 33, 34)) {
            assertEquals(PermissionRoute.NotificationSettings, PermissionRoute.forPermission(settings, sdk, { true }, { true }, { false }))
            assertEquals(PermissionRoute.AlreadyGranted, PermissionRoute.forPermission(settings, sdk, { true }, { true }, { true }))
        }
    }

    @Test fun remindersChannelOffOpensTheChannelSettingsAtEveryLevel() {
        val settings = "android.settings.CHANNEL_NOTIFICATION_SETTINGS"
        for (sdk in listOf(26, 30, 33, 34)) {
            assertEquals(
                PermissionRoute.ChannelNotificationSettings,
                PermissionRoute.forPermission(settings, sdk, { true }, { true }, { false }),
            )
            assertEquals(PermissionRoute.AlreadyGranted, PermissionRoute.forPermission(settings, sdk, { true }, { true }, { true }))
        }
    }
}
