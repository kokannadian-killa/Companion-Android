package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The overlay hook only opens PushToTalkActivity. It has no mic, recognizer, foreground service or mood to touch. */
class OverlayVoiceSessionTest {
    private var visible = true
    private var cardPending = false
    private var launches = 0
    private val anchor = OverlayAnchor(10, 20, 96, 96)
    private val session = OverlayVoiceSession({ visible }, { cardPending }, { launches++ })

    @After fun tearDown() {
        OverlayHooks.voice = null
    }

    @Test fun longPressOpensThePushToTalkScreen() {
        session.onLongPressStart(anchor)
        assertEquals(1, launches)
    }

    @Test fun releaseAndCancelDoNothing() {
        session.onLongPressStart(anchor)
        session.onLongPressEnd()
        session.onCancel()
        session.onCancel() // e.g. chat came to the front
        assertEquals("the activity owns press and release", 1, launches)
    }

    @Test fun invisibleOverlayOpensNothing() {
        visible = false
        session.onLongPressStart(anchor)
        assertEquals(0, launches)
    }

    @Test fun pendingCardIsASilentNoop() {
        cardPending = true
        session.onLongPressStart(anchor)
        assertEquals(0, launches)
    }

    @Test fun hookHasNoMicrophoneDependency() {
        val types =
            OverlayVoiceSession::class.java.declaredFields.map { it.type.name } +
                OverlayVoiceSession::class.java.declaredConstructors.flatMap { c -> c.parameterTypes.map { it.name } }
        val micTypes = types.filter { it.startsWith("com.kokannadian.companion.voice") || it.contains("Recognizer") }
        assertEquals("the overlay path holds no mic, recognizer or VoiceController", emptyList<String>(), micTypes)
    }

    @Test fun uninstallOnlyClearsOurOwnHook() {
        val other = OverlayVoiceSession({ true }, { false }, {})
        OverlayHooks.voice = other
        OverlayVoiceInstaller.uninstall() // never installed: leaves someone else's hook alone
        assertSame(other, OverlayHooks.voice)
        OverlayHooks.voice = null
        assertNull(OverlayHooks.voice)
    }
}
