package com.kokannadian.companion.app.onboarding

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.permissions.ActivityPermissionRequester
import com.kokannadian.companion.app.permissions.PermissionCopy
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * Onboarding with notifications switched off in Settings, on API 26 and 30 (no runtime permission, so no step unless
 * they're off) and 33/34 (permission granted, app switch off): the Notifications step shows, its button opens this app's
 * notification settings (ACTION_APP_NOTIFICATION_SETTINGS + EXTRA_APP_PACKAGE), and coming back re-reads the switch.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 33, 34])
class OnboardingNotificationsOffTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val nm: NotificationManager = app.getSystemService(NotificationManager::class.java)
    private val sdk = Build.VERSION.SDK_INT
    private val scope = CoroutineScope(Dispatchers.Main)
    private lateinit var controller: ActivityController<ComponentActivity>
    private lateinit var requester: ActivityPermissionRequester

    private fun launch() {
        if (sdk >= Build.VERSION_CODES.TIRAMISU) shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller = Robolectric.buildActivity(ComponentActivity::class.java)
        requester = ActivityPermissionRequester(controller.get())
        controller.setup()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun pages() =
        OnboardingPage.pagesFor(
            sdk,
            requester.status(CompanionPermission.NOTIFICATIONS),
            requester.status(CompanionPermission.EXACT_ALARMS),
        )

    @After fun tearDown() = scope.cancel()

    @Test fun notificationsOnMeansNoStep() {
        launch()
        assertFalse("API $sdk", OnboardingPage.Notifications in pages())
    }

    @Test fun appBlockedWithChannelStillOnShowsTheStepThatOpensSettings() {
        nm.createNotificationChannel(
            NotificationChannel(CompanionPermission.REMINDERS_CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH),
        )
        shadowOf(nm).setNotificationsEnabled(false)
        launch()
        assertEquals(PermissionStatus.DENIED, requester.status(CompanionPermission.NOTIFICATIONS))
        assertTrue("API $sdk", OnboardingPage.Notifications in pages())
        assertTrue("button reads Open settings", requester.willOpenSettings(CompanionPermission.NOTIFICATIONS))

        val result = scope.async { requester.request(CompanionPermission.NOTIFICATIONS) }
        idle()
        val started = shadowOf(controller.get()).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, started.action)
        assertEquals(app.packageName, started.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertFalse("waits until the user is back", result.isCompleted)

        controller.pause().stop()
        shadowOf(nm).setNotificationsEnabled(true)
        controller.restart().start().resume()
        idle()
        val expected = if (sdk >= Build.VERSION_CODES.TIRAMISU) PermissionStatus.GRANTED else PermissionStatus.NOT_REQUIRED
        assertEquals(expected, result.getCompleted())
        assertFalse(OnboardingPage.Notifications in pages())
    }

    @Test fun remindersChannelBlockedAlsoShowsTheStep() {
        nm.createNotificationChannel(
            NotificationChannel(CompanionPermission.REMINDERS_CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_NONE),
        )
        launch()
        assertEquals(PermissionStatus.DENIED, requester.status(CompanionPermission.NOTIFICATIONS))
        assertTrue("API $sdk", OnboardingPage.Notifications in pages())
        assertTrue(requester.willOpenSettings(CompanionPermission.NOTIFICATIONS))
    }

    @Test fun remindersChannelOnlyOffOpensTheChannelsOwnSettings() {
        nm.createNotificationChannel(
            NotificationChannel(CompanionPermission.REMINDERS_CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_NONE),
        )
        launch()
        assertTrue("channel-specific copy", requester.remindersChannelOnlyOff())
        assertTrue(PermissionCopy.NOTIF_CHANNEL_BLOCKED_HINT.contains("switch Reminders on"))

        val result = scope.async { requester.request(CompanionPermission.NOTIFICATIONS) }
        idle()
        val started = shadowOf(controller.get()).nextStartedActivity
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, started.action)
        assertEquals(app.packageName, started.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertEquals(CompanionPermission.REMINDERS_CHANNEL_ID, started.getStringExtra(Settings.EXTRA_CHANNEL_ID))
        assertFalse("waits until the user is back", result.isCompleted)
        controller.pause().stop()
        controller.restart().start().resume()
        idle()
        assertEquals("still off: not a grant", PermissionStatus.DENIED, result.getCompleted())
    }

    @Test fun wholeAppOffKeepsTheAppWideCopy() {
        shadowOf(nm).setNotificationsEnabled(false)
        launch()
        assertFalse(requester.remindersChannelOnlyOff())
    }
}
