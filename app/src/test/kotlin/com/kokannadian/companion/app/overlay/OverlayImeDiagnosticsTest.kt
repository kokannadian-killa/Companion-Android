package com.kokannadian.companion.app.overlay

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** K8 probe diagnostics: the debug-only About line in each probe state, and nothing at all on the release path. */
class OverlayImeDiagnosticsTest {
    @Before fun fresh() = OverlayImeDiagnostics.resetForTest()

    @After fun cleanUp() = OverlayImeDiagnostics.resetForTest()

    private fun debugLine() = OverlayImeDiagnostics.line(debug = true)!!

    @Test fun notAddedYet() {
        assertEquals("K8 probe: not added yet · last keyboard: none seen", debugLine())
    }

    @Test fun addedWithNoKeyboardSeen() {
        OverlayImeDiagnostics.probeAdded()
        assertEquals("K8 probe: added · last keyboard: none seen", debugLine())
    }

    @Test fun addedAndTheInsetsSawTheKeyboard() {
        OverlayImeDiagnostics.probeAdded()
        val ime = ImeState(visible = true, bottomPx = 812)
        OverlayImeDiagnostics.reading(ime, OverlayImeDiagnostics.sourceOf(ime, insetsVisible = true, insetsBottom = 812, minImePx = 200))
        assertEquals("K8 probe: added · last keyboard 812 px via insets (API 30+)", debugLine())
    }

    @Test fun addedAndTheVisibleFrameSawTheKeyboard() {
        OverlayImeDiagnostics.probeAdded()
        val ime = ImeState(visible = true, bottomPx = 760)
        // Below API 30 there are no insets (null); on 30+ they can be missing or too small to count.
        for (insets in listOf<Pair<Boolean?, Int>>(null to 0, false to 0, true to 50)) {
            assertEquals(
                insets.toString(),
                ImeProbeSource.VISIBLE_FRAME,
                OverlayImeDiagnostics.sourceOf(ime, insets.first, insets.second, minImePx = 200),
            )
        }
        OverlayImeDiagnostics.reading(ime, ImeProbeSource.VISIBLE_FRAME)
        assertEquals("K8 probe: added · last keyboard 760 px via visible frame", debugLine())
    }

    @Test fun aHiddenReadingKeepsTheLastKeyboardSeen() {
        OverlayImeDiagnostics.probeAdded()
        OverlayImeDiagnostics.reading(ImeState(visible = true, bottomPx = 812), ImeProbeSource.INSETS)
        val hidden = ImeState.HIDDEN
        assertNull(OverlayImeDiagnostics.sourceOf(hidden, insetsVisible = false, insetsBottom = 0, minImePx = 200))
        OverlayImeDiagnostics.reading(hidden, null)
        assertEquals("K8 probe: added · last keyboard 812 px via insets (API 30+)", debugLine())
    }

    @Test fun failedWithTheReason() {
        // A plain JVM exception: android.jar's stub WindowManager.BadTokenException drops its message here.
        OverlayImeDiagnostics.probeFailed(SecurityException("Unable to add window -- permission denied for window type 2038"))
        assertEquals(
            "K8 probe: failed (SecurityException: Unable to add window -- permission denied for window type 2038) · " +
                "last keyboard: none seen",
            debugLine(),
        )
    }

    @Test fun failedWithNoReasonOrALongOne() {
        OverlayImeDiagnostics.probeFailed(null)
        assertEquals("K8 probe: failed (reason unknown) · last keyboard: none seen", debugLine())
        OverlayImeDiagnostics.probeFailed(IllegalStateException("x".repeat(500)))
        val line = debugLine()
        assertTrue(line, line.startsWith("K8 probe: failed (IllegalStateException: xxx"))
        assertTrue(line, line.contains("…) · "))
        assertEquals("the reason is cut to 80 characters", 80, OverlayImeDiagnostics.state.failure!!.length)
    }

    @Test fun removedAfterMayaIsHidden() {
        OverlayImeDiagnostics.probeAdded()
        OverlayImeDiagnostics.probeRemoved()
        assertEquals("K8 probe: removed (Maya hidden) · last keyboard: none seen", debugLine())
        OverlayImeDiagnostics.probeAdded()
        assertEquals("K8 probe: added · last keyboard: none seen", debugLine())
    }

    @Test fun releasePathShowsNothingInAnyState() {
        val states =
            listOf(
                ImeProbeState(),
                ImeProbeState(ImeProbeState.Status.ADDED, lastImePx = 812, lastSource = ImeProbeSource.INSETS),
                ImeProbeState(ImeProbeState.Status.ADDED, lastImePx = 760, lastSource = ImeProbeSource.VISIBLE_FRAME),
                ImeProbeState(ImeProbeState.Status.FAILED, failure = "BadTokenException"),
                ImeProbeState(ImeProbeState.Status.REMOVED),
            )
        for (s in states) {
            assertNull(s.toString(), OverlayImeDiagnostics.line(debug = false, s = s))
            assertTrue(s.toString(), OverlayImeDiagnostics.line(debug = true, s = s)!!.startsWith(OverlayImeDiagnostics.PREFIX))
        }
    }
}
