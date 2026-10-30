package com.kokannadian.companion.app.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.permissions.ActivityPermissionRequester
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/**
 * Onboarding's permission steps from the real [ActivityPermissionRequester] on each API level, including minSdk 26
 * (Android 8.0): there, neither notifications (POST_NOTIFICATIONS is API 33) nor exact alarms (API 31) is a runtime
 * permission, so onboarding is only the intro pages and nothing is asked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 31, 33, 34])
class OnboardingSdkLevelsTest {
    private fun requester(): ActivityPermissionRequester {
        val c = Robolectric.buildActivity(ComponentActivity::class.java)
        val r = ActivityPermissionRequester(c.get())
        c.setup()
        return r
    }

    private fun pages(r: ActivityPermissionRequester) =
        OnboardingPage.pagesFor(
            Build.VERSION.SDK_INT,
            r.status(CompanionPermission.NOTIFICATIONS),
            r.status(CompanionPermission.EXACT_ALARMS),
        )

    @After fun tearDown() = ShadowAlarmManager.reset()

    @Test fun permissionStepsMatchTheApiLevel() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false) // nothing granted yet (only read on API 31+)
        val sdk = Build.VERSION.SDK_INT
        val expected =
            buildList {
                addAll(OnboardingPage.intro)
                if (sdk >= 33) add(OnboardingPage.Notifications)
                if (sdk >= 31) add(OnboardingPage.ExactAlarms)
            }
        assertEquals("API $sdk", expected, pages(requester()))
    }

    @Config(sdk = [26, 30])
    @Test
    fun android8To11AskForNothing() {
        val r = requester()
        assertEquals(PermissionStatus.NOT_REQUIRED, r.status(CompanionPermission.EXACT_ALARMS))
        assertEquals(OnboardingPage.intro, pages(r))
    }

    @Config(sdk = [26, 30, 31])
    @Test
    fun belowAndroid13NotificationsNeedNoPrompt() {
        assertEquals(PermissionStatus.NOT_REQUIRED, requester().status(CompanionPermission.NOTIFICATIONS))
    }

    @Config(sdk = [33, 34]) // POST_NOTIFICATIONS exists from API 33
    @Test
    fun android13PlusAsksForPostNotifications() {
        val r = requester()
        assertEquals(PermissionStatus.DENIED, r.status(CompanionPermission.NOTIFICATIONS))
        shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(PermissionStatus.GRANTED, r.status(CompanionPermission.NOTIFICATIONS))
    }
}
