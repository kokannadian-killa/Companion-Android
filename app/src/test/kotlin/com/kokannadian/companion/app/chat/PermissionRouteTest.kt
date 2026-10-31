package com.kokannadian.companion.app.chat

import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.SettingsRoute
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

    /**
     * Pin for the card-only path: the chat screen calls settingsUnavailable() only for the notification Settings routes.
     * Each of those must be a [SettingsRoute] (so ChatController gives it an explicit line). The `when` has no else, so a
     * new [PermissionRoute] doesn't compile here until someone decides whether it can end in settings_unavailable.
     */
    @Test fun everyRouteThatCanEndInSettingsUnavailableIsAnExplicitSettingsRoute() {
        fun settingsRouteFor(r: PermissionRoute): SettingsRoute? =
            when (r) {
                PermissionRoute.NotificationSettings -> SettingsRoute.APP_NOTIFICATION_SETTINGS
                PermissionRoute.ChannelNotificationSettings -> SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS
                // These never call settingsUnavailable() on the card-only path: a dialog (POST_NOTIFICATIONS included; a
                // permanently denied one just answers "denied"), the exact-alarm page (no fallback chain) or nothing.
                // The requester path's permanently denied POST_NOTIFICATIONS is SettingsRoute.POST_NOTIFICATIONS_DENIED.
                PermissionRoute.AlreadyGranted, PermissionRoute.ExactAlarmSettings, is PermissionRoute.Runtime -> null
            }
        val card = { p: String -> PermissionRoute.forPermission(p, 34, { false }, { false }, { false }) }
        assertEquals(
            SettingsRoute.APP_NOTIFICATION_SETTINGS,
            settingsRouteFor(card(CompanionPermission.NOTIFICATION_SETTINGS)),
        )
        assertEquals(
            SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS,
            settingsRouteFor(card(CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS)),
        )
        for (r in SettingsRoute.entries) for (v in r.cardValues) assertEquals(r, SettingsRoute.of(v))
        assertEquals(
            setOf(
                SettingsRoute.APP_NOTIFICATION_SETTINGS,
                SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS,
                SettingsRoute.POST_NOTIFICATIONS_DENIED,
                SettingsRoute.EXACT_ALARMS,
                SettingsRoute.CALENDAR,
            ),
            SettingsRoute.entries.toSet(),
        )
    }
}
