package com.kokannadian.companion.app.permissions

import android.Manifest
import android.app.AlarmManager
import android.app.Application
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/** The real requester on a Robolectric activity: status per API level and the exact-alarm Settings round trip. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ActivityPermissionRequesterTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(Dispatchers.Main)

    private lateinit var controller: ActivityController<ComponentActivity>
    private lateinit var requester: ActivityPermissionRequester

    private fun launch() {
        controller = Robolectric.buildActivity(ComponentActivity::class.java)
        // Field-init timing as in MainActivity: built before the activity reaches STARTED.
        requester = ActivityPermissionRequester(controller.get())
        controller.setup()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @After fun tearDown() {
        scope.cancel()
        ShadowAlarmManager.reset()
    }

    @Test
    @Config(sdk = [34])
    fun android14StartsDeniedAndReadsGrants() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        launch()
        assertEquals(PermissionStatus.DENIED, requester.status(CompanionPermission.NOTIFICATIONS))
        assertEquals(PermissionStatus.DENIED, requester.status(CompanionPermission.EXACT_ALARMS))
        assertFalse("first ask shows the system dialog", requester.willOpenSettings(CompanionPermission.NOTIFICATIONS))
        assertTrue(requester.willOpenSettings(CompanionPermission.EXACT_ALARMS))

        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertEquals(PermissionStatus.GRANTED, requester.status(CompanionPermission.NOTIFICATIONS))
        assertEquals(PermissionStatus.GRANTED, requester.status(CompanionPermission.EXACT_ALARMS))
    }

    @Test
    @Config(sdk = [34])
    fun exactAlarmRequestOpensOurSettingsPageAndRechecksOnReturn() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        launch()
        val result = scope.async { requester.request(CompanionPermission.EXACT_ALARMS) }
        idle()
        val started = shadowOf(controller.get()).nextStartedActivity
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, started.action)
        assertEquals("package:${app.packageName}", started.dataString)
        assertFalse("waits until the user is back", result.isCompleted)

        controller.pause().stop()
        ShadowAlarmManager.setCanScheduleExactAlarms(true) // user flips the switch in Settings
        controller.restart().start().resume()
        idle()
        assertTrue(result.isCompleted)
        assertEquals(PermissionStatus.GRANTED, result.getCompleted())
    }

    @Test
    @Config(sdk = [34])
    fun comingBackWithoutGrantingReportsDenied() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        launch()
        val result = scope.async { requester.request(CompanionPermission.EXACT_ALARMS) }
        idle()
        controller.pause().stop()
        controller.restart().start().resume()
        idle()
        assertEquals(PermissionStatus.DENIED, result.getCompleted())
    }

    @Test
    @Config(sdk = [26, 30])
    fun android8To11NeedNothingAndOpenNothing() {
        launch()
        assertEquals(PermissionStatus.NOT_REQUIRED, requester.status(CompanionPermission.NOTIFICATIONS))
        assertEquals(PermissionStatus.NOT_REQUIRED, requester.status(CompanionPermission.EXACT_ALARMS))
        val result = scope.async { requester.request(CompanionPermission.EXACT_ALARMS) }
        idle()
        assertEquals(PermissionStatus.NOT_REQUIRED, result.getCompleted())
        assertNull(shadowOf(controller.get()).nextStartedActivity)
    }

    @Test
    @Config(sdk = [26, 34])
    fun calendarNeedsNoPermission() {
        launch()
        assertEquals(PermissionStatus.NOT_REQUIRED, requester.status(CompanionPermission.CALENDAR))
        assertFalse(requester.willOpenSettings(CompanionPermission.CALENDAR))
        assertTrue(app.getSystemService(AlarmManager::class.java) != null)
    }
}
