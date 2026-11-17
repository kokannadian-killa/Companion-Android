package com.kokannadian.companion.app.launch

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins today's values of Ko's launch decisions that live in the app module (docs/store/KO-DECISION-HOOKS.md).
 * When Ko decides, change the one line the hooks doc names, then update the expected value here in the same PR.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LaunchDecisionsAppTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Decision #3: app/src/main/res/values/strings.xml, app_name. */
    @Test fun appNameIsTheCurrentWorkingName() {
        assertEquals("Companion", app.getString(R.string.app_name))
    }

    /** Decision #4: app/build.gradle.kts, launchApplicationId. */
    @Test fun applicationIdIsTheCurrentPlaceholder() {
        assertEquals("com.kokannadian.companion", BuildConfig.APPLICATION_ID)
        assertEquals(BuildConfig.APPLICATION_ID, app.packageName)
    }
}
