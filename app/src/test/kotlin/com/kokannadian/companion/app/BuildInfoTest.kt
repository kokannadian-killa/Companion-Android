package com.kokannadian.companion.app

import com.kokannadian.companion.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildInfoTest {
    @Test fun aboutLineFormatsIsoUtc() {
        assertEquals(
            "Companion 0.0.1+abc1234 · built 2026-10-29 19:30 UTC",
            BuildInfo.aboutLine("0.0.1+abc1234", "2026-10-29T19:30:05Z", appName = "Companion"),
        )
    }

    @Test fun aboutLineKeepsUnparseableTime() {
        assertEquals("Companion 0.0.1+nogit · built unknown", BuildInfo.aboutLine("0.0.1+nogit", "unknown", "Companion"))
    }

    @Test fun buildConfigHasVersionWithShaAndUtcBuildTime() {
        assertTrue(BuildConfig.VERSION_NAME, Regex("""^\d+\.\d+\.\d+\+([0-9a-f]{7}(-dirty)?|nogit)$""").matches(BuildConfig.VERSION_NAME))
        assertTrue(BuildConfig.VERSION_NAME.endsWith("+" + BuildConfig.GIT_SHA))
        assertTrue(BuildConfig.BUILD_TIME, Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z$""").matches(BuildConfig.BUILD_TIME))
    }
}
