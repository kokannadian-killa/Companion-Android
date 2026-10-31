package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.BuildConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Release variant: the About page's gate (BuildConfig.DEBUG) shows no K8 probe line. */
class ReleaseImeDiagnosticsGateTest {
    @Test
    fun `release build shows no K8 probe line`() {
        assertFalse(BuildConfig.DEBUG)
        assertNull(OverlayImeDiagnostics.line(BuildConfig.DEBUG))
    }
}
