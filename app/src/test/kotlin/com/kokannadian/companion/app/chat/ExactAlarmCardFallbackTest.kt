package com.kokannadian.companion.app.chat

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The chat card's exact-alarm Open settings on the card-only path (no real PermissionRequester attached, ChatScreen's
 * PermissionRoute.ExactAlarmSettings branch). Robolectric's checkActivities makes an intent no activity resolves throw
 * ActivityNotFoundException, like a phone without the Alarms & reminders screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 34])
class ExactAlarmCardFallbackTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** A ComponentActivity with the card's StartActivityForResult launcher registered, as ChatScreen does. */
    private fun launcherActivity(): Pair<ComponentActivity, (Intent) -> Unit> {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        val activity = controller.get()
        val launcher = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
        controller.setup()
        shadowOf(app).checkActivities(true)
        return activity to { i: Intent -> launcher.launch(i) }
    }

    /** Reproduction: the old card code launched only this one screen, uncaught, so a phone without it crashed. */
    @Test fun launchingOnlyTheExactAlarmScreenThrowsWhenItDoesntResolve() {
        val (_, launch) = launcherActivity()
        val only = exactAlarmSettingsIntent(app)
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, only.action)
        assertThrows(ActivityNotFoundException::class.java) { launch(only) }
    }

    @Test fun theCardTriesTheExactAlarmScreenThenAppDetails() {
        val intents = exactAlarmSettingsIntents(app)
        assertEquals(
            listOf(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            intents.map { it.action },
        )
        intents.forEach { assertEquals("package:${app.packageName}", it.dataString) }
    }

    /** The fix: no exact-alarm screen, so the card's launcher opens app details; no crash, nothing reported. */
    @Test fun noExactAlarmScreenOpensAppDetailsThroughTheCardsLauncher() {
        val details = appDetailsSettingsIntent(app)
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).addResolveInfoForIntent(
            details,
            ResolveInfo().apply {
                activityInfo =
                    ActivityInfo().apply {
                        packageName = "com.android.settings"
                        name = "com.android.settings.InstalledAppDetails"
                    }
            },
        )
        val (activity, launch) = launcherActivity()
        var nothingOpened = 0
        openExactAlarmSettings(exactAlarmSettingsIntents(app), launch) { nothingOpened++ }
        assertEquals(0, nothingOpened)
        assertEquals(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            shadowOf(activity).nextStartedActivityForResult.intent.action,
        )
    }

    /** Neither screen resolves: no crash, and the card reports "not allowed" (DENIED) exactly once. */
    @Test fun neitherScreenOpensReportsNotAllowedOnceWithoutThrowing() {
        val (activity, launch) = launcherActivity()
        val tried = mutableListOf<String?>()
        var nothingOpened = 0
        openExactAlarmSettings(exactAlarmSettingsIntents(app), {
            tried += it.action
            launch(it)
        }) { nothingOpened++ }
        assertEquals(listOf(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Settings.ACTION_APPLICATION_DETAILS_SETTINGS), tried)
        assertEquals(1, nothingOpened)
        assertNull(shadowOf(activity).nextStartedActivityForResult)
    }

    /** A SecurityException (screen not exported) moves on too, as in ActivityPermissionRequester.openSettings. */
    @Test fun securityExceptionMovesOnToAppDetails() {
        val opened = mutableListOf<String?>()
        var nothingOpened = 0
        openExactAlarmSettings(
            exactAlarmSettingsIntents(app),
            {
                if (it.action ==
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                ) {
                    throw SecurityException("not exported")
                } else {
                    opened += it.action
                }
            },
        ) { nothingOpened++ }
        assertEquals(listOf(Settings.ACTION_APPLICATION_DETAILS_SETTINGS), opened)
        assertEquals(0, nothingOpened)
    }
}
