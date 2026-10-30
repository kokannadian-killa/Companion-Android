package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import org.junit.Assert.assertEquals
import org.junit.Test

class StripForTest {
    @Test fun thinkingUsesThinkStrip() = assertEquals(THINK_STRIP, stripFor(AvatarState.THINKING))
    @Test fun celebrateUsesCelebrateStrip() = assertEquals(CELEBRATE_STRIP, stripFor(AvatarState.CELEBRATE))
    @Test fun talkingUsesTalkStrip() = assertEquals(TALK_STRIP, stripFor(AvatarState.TALKING))
    @Test fun idleFallback() = assertEquals(IDLE_STRIP, stripFor(AvatarState.LISTENING))
}
