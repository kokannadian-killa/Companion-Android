package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The overlay opens PushToTalkActivity itself, and only while no hook is set. Voice installs no hook, and the
 * (unused) hook class does nothing and holds no mic, recognizer or VoiceController.
 */
class OverlayVoiceSessionTest {
    @After fun tearDown() {
        OverlayHooks.voice = null
    }

    @Test fun voiceInstallsNoHookSoTheOverlayOpensThePushToTalkScreen() {
        assertNull(OverlayHooks.voice)
    }

    @Test fun hookCallsAreNoOps() {
        val s = OverlayVoiceSession()
        s.onLongPressStart(OverlayAnchor(10, 20, 96, 96))
        s.onLongPressEnd()
        s.onCancel()
        assertNull(OverlayHooks.voice)
    }

    @Test fun hookHasNoMicrophoneDependency() {
        val types = OverlayVoiceSession::class.java.declaredFields.map { it.type.name }
        assertEquals(emptyList<String>(), types.filter { it.startsWith("com.kokannadian.companion.voice") || it.contains("Recognizer") })
    }

    @Test fun uninstallOnlyClearsOurOwnHook() {
        val other = OverlayVoiceSession()
        OverlayHooks.voice = other
        OverlayVoiceInstaller.uninstall() // never installed: leaves someone else's hook alone
        assertSame(other, OverlayHooks.voice)
    }
}
