package com.kokannadian.companion.app.overlay

import com.kokannadian.companion.BuildConfig
import org.junit.Assert.assertTrue
import org.junit.Test

/** Debug variant: the About page's gate (BuildConfig.DEBUG) shows the K8 probe line. */
class DebugImeDiagnosticsGateTest {
    @Test
    fun `debug build shows the K8 probe line`() {
        assertTrue(BuildConfig.DEBUG)
        assertTrue(OverlayImeDiagnostics.line(BuildConfig.DEBUG)!!.startsWith(OverlayImeDiagnostics.PREFIX))
    }
}
