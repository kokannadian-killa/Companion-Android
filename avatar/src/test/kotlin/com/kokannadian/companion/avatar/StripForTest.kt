package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

class StripForTest {
    @Test fun thinkingUsesThinkStrip() = assertEquals(THINK_STRIP, stripFor(AvatarState.THINKING))

    @Test fun celebrateUsesCelebrateStrip() = assertEquals(CELEBRATE_STRIP, stripFor(AvatarState.CELEBRATE))

    @Test fun talkingUsesTalkStrip() = assertEquals(TALK_STRIP, stripFor(AvatarState.TALKING))

    @Test fun idleFallback() = assertEquals(IDLE_STRIP, stripFor(AvatarState.LISTENING))

    @Test fun concernedUsesConcernedStrip() = assertEquals(CONCERNED_STRIP, stripFor(AvatarState.CONCERNED))

    @Test fun confusedSharesConcernedStrip() = assertEquals(CONCERNED_STRIP, stripFor(AvatarState.CONFUSED))

    @Test fun sleepyUsesSleepyStrip() = assertEquals(SLEEPY_STRIP, stripFor(AvatarState.SLEEPY))

    @Test fun waveUsesWaveStrip() = assertEquals(WAVE_STRIP, stripFor(AvatarState.WAVE))

    /** Every state's strip file exists and its PNG width matches frames x FRAME_W (reads the IHDR header). */
    @Test fun everyStripFileMatchesItsFrameCount() {
        AvatarState.entries.map(::stripFor).distinct().forEach { strip ->
            val f = File("src/main/assets/${strip.asset}")
            assertNotNull("missing ${strip.asset}", f.takeIf { it.exists() })
            val b = f.readBytes()
            val w =
                ((b[16].toInt() and 0xff) shl 24) or ((b[17].toInt() and 0xff) shl 16) or ((b[18].toInt() and 0xff) shl 8) or
                    (b[19].toInt() and 0xff)
            val h =
                ((b[20].toInt() and 0xff) shl 24) or ((b[21].toInt() and 0xff) shl 16) or ((b[22].toInt() and 0xff) shl 8) or
                    (b[23].toInt() and 0xff)
            assertEquals("${strip.asset} width", strip.frames * FRAME_W, w)
            assertEquals("${strip.asset} height", FRAME_H, h)
        }
    }
}
