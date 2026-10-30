package com.kokannadian.companion.app.permissions

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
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
 * ActivityPermissionRequester.openSettings with only the Reminders channel off: channel page, then the app's notification
 * settings, then app details. A page that throws (ActivityNotFoundException or SecurityException) moves on to the next;
 * when all three throw, request() returns SETTINGS_UNAVAILABLE at once instead of waiting for a return that never comes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class SettingsFallbackChainTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val nm: NotificationManager = app.getSystemService(NotificationManager::class.java)
    private val scope = CoroutineScope(Dispatchers.Main)
    private lateinit var controller: ActivityController<ComponentActivity>
    private val tried = mutableListOf<String?>()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @After fun tearDown() = scope.cancel()

    /** Channel-only-off state; [failing] maps an intent action to the exception its page throws. */
    private fun requester(failing: Map<String, RuntimeException>): ActivityPermissionRequester {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        }
        nm.createNotificationChannel(
            NotificationChannel(CompanionPermission.REMINDERS_CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_NONE),
        )
        controller = Robolectric.buildActivity(ComponentActivity::class.java)
        val activity = controller.get()
        val r =
            ActivityPermissionRequester(activity) { intent: Intent ->
                tried += intent.action
                failing[intent.action]?.let { throw it }
                activity.startActivity(intent)
            }
        controller.setup()
        assertTrue(r.remindersChannelOnlyOff())
        return r
    }

    @Test fun theChainIsChannelThenAppNotificationsThenAppDetails() {
        val r = requester(emptyMap())
        assertEquals(
            listOf(
                Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS,
                Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            ),
            r.notificationSettingsIntent().map { it.action },
        )
    }

    @Test fun channelPageThrowsSoTheAppPageOpensAndItWaits() {
        val r = requester(mapOf(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS to ActivityNotFoundException()))
        val result = scope.async { r.request(CompanionPermission.NOTIFICATIONS) }
        idle()
        assertEquals(listOf(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, Settings.ACTION_APP_NOTIFICATION_SETTINGS), tried)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(controller.get()).nextStartedActivity.action)
        assertFalse("waits until the user is back", result.isCompleted)
        controller
            .pause()
            .stop()
            .restart()
            .start()
            .resume()
        idle()
        assertEquals(PermissionStatus.DENIED, result.getCompleted()) // channel still off: not SETTINGS_UNAVAILABLE
    }

    @Test fun channelAndAppPagesThrowSoAppDetailsOpens() {
        val r =
            requester(
                mapOf(
                    Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS to ActivityNotFoundException(),
                    Settings.ACTION_APP_NOTIFICATION_SETTINGS to SecurityException("not exported"),
                ),
            )
        val result = scope.async { r.request(CompanionPermission.NOTIFICATIONS) }
        idle()
        assertEquals(3, tried.size)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(controller.get()).nextStartedActivity.action)
        assertFalse(result.isCompleted)
        controller
            .pause()
            .stop()
            .restart()
            .start()
            .resume()
        idle()
        assertEquals(PermissionStatus.DENIED, result.getCompleted())
    }

    @Test fun allThreeThrowIncludingSecurityExceptionGivesSettingsUnavailableWithoutWaiting() {
        val r =
            requester(
                mapOf(
                    Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS to SecurityException("blocked"),
                    Settings.ACTION_APP_NOTIFICATION_SETTINGS to ActivityNotFoundException(),
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS to SecurityException("blocked"),
                ),
            )
        val result = scope.async { r.request(CompanionPermission.NOTIFICATIONS) }
        idle()
        assertEquals(3, tried.size)
        assertTrue("no wait for a screen that never opened", result.isCompleted)
        assertEquals(PermissionStatus.SETTINGS_UNAVAILABLE, result.getCompleted())
        assertEquals(null, shadowOf(controller.get()).nextStartedActivity)
    }
}
