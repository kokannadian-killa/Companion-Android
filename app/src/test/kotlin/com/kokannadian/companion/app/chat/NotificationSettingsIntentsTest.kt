package com.kokannadian.companion.app.chat

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.core.permissions.CompanionPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the chat card's Open settings button launches, and its fallbacks when a screen doesn't exist (minSdk 26+). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 33, 34])
class NotificationSettingsIntentsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun channelRouteOpensTheRemindersChannelThenAppNotificationsThenAppDetails() {
        val intents = notificationSettingsIntents(app, PermissionRoute.ChannelNotificationSettings)
        assertEquals(
            listOf(
                Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS,
                Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            ),
            intents.map { it.action },
        )
        assertEquals(app.packageName, intents[0].getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertEquals(CompanionPermission.REMINDERS_CHANNEL_ID, intents[0].getStringExtra(Settings.EXTRA_CHANNEL_ID))
        assertEquals(app.packageName, intents[1].getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertEquals("package:${app.packageName}", intents[2].dataString)
    }

    @Test fun appRouteOpensAppNotificationsThenAppDetails() {
        val intents = notificationSettingsIntents(app, PermissionRoute.NotificationSettings)
        assertEquals(
            listOf(Settings.ACTION_APP_NOTIFICATION_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            intents.map { it.action },
        )
        assertTrue(notificationSettingsIntents(app, PermissionRoute.ExactAlarmSettings).isEmpty())
    }

    @Test fun activityNotFoundFallsBackToTheNextScreen() {
        val tried = mutableListOf<String?>()
        val opened =
            launchFirst(notificationSettingsIntents(app, PermissionRoute.ChannelNotificationSettings)) { i: Intent ->
                tried += i.action
                if (i.action != Settings.ACTION_APPLICATION_DETAILS_SETTINGS) throw ActivityNotFoundException()
            }
        assertTrue(opened)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, tried.last())
        assertEquals(3, tried.size)
        assertFalse(
            launchFirst(notificationSettingsIntents(app, PermissionRoute.NotificationSettings)) { throw ActivityNotFoundException() },
        )
    }
}
