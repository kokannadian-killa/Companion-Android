package com.kokannadian.companion.app.overlay

import android.app.Application
import android.app.ForegroundServiceStartNotAllowedException
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/**
 * RC crash audit (f): Android refusing the overlay's foreground-service start (the app is already in the background,
 * e.g. the user left during the splash on Android 15+) must not crash the app. [OverlayService.start] returns false,
 * nothing is started, and the user's switch is left as it was so the next open tries again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OverlayStartGuardTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun refusedForegroundServiceStartDoesNotCrashAndStartsNothing() {
        ShadowSettings.setCanDrawOverlays(true)
        OverlayPrefs(app).enabled = true
        val started =
            OverlayService.start(app) { throw ForegroundServiceStartNotAllowedException("app is in the background") }
        assertFalse(started)
        assertNull("no service started", shadowOf(app).nextStartedService)
        assertTrue("the switch keeps its value: the next open tries again", OverlayPrefs(app).enabled)
    }

    @Test fun anyIllegalStateFromTheStartIsCaughtToo() {
        ShadowSettings.setCanDrawOverlays(true)
        assertFalse(OverlayService.start(app) { throw IllegalStateException("Not allowed to start service") })
    }

    @Test fun startsWhenAndroidAllowsIt() {
        ShadowSettings.setCanDrawOverlays(true)
        val intents = mutableListOf<Intent>()
        assertTrue(OverlayService.start(app) { intents += it })
        assertEquals(OverlayService::class.java.name, intents.single().component?.className)
    }

    @Test fun noOverlayPermissionStartsNothing() {
        ShadowSettings.setCanDrawOverlays(false)
        val intents = mutableListOf<Intent>()
        assertFalse(OverlayService.start(app) { intents += it })
        assertTrue(intents.isEmpty())
    }
}
