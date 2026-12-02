package com.kokannadian.companion.actions.reminders

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * A reminder notification opens the launcher alias's real activity, not the alias: the app has one launcher
 * activity-alias per companion and the enabled one can change while the notification sits in the shade.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class ReminderLaunchAliasRobolectricTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun aliasResolvesToItsTargetActivity() {
        val alias = ComponentName(app.packageName, "com.example.LauncherKai")
        shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = app.packageName
                name = alias.className
                targetActivity = "com.example.MainActivity"
            },
        )
        val out = AndroidReminderNotifier.stableLaunchIntent(app, Intent(Intent.ACTION_MAIN).setComponent(alias))
        assertEquals(ComponentName(app.packageName, "com.example.MainActivity"), out.component)
    }

    @Test fun plainActivityAndUnknownComponentStayAsIs() {
        val plain = ComponentName(app.packageName, "com.example.Plain")
        shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = app.packageName
                name = plain.className
            },
        )
        assertEquals(plain, AndroidReminderNotifier.stableLaunchIntent(app, Intent().setComponent(plain)).component)
        val unknown = ComponentName(app.packageName, "com.example.Missing")
        assertEquals(unknown, AndroidReminderNotifier.stableLaunchIntent(app, Intent().setComponent(unknown)).component)
        assertEquals(null, AndroidReminderNotifier.stableLaunchIntent(app, Intent()).component)
    }
}
