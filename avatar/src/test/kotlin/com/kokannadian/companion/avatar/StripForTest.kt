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

    @Test fun walkLeftUsesWalkLeftStrip() = assertEquals(WALK_LEFT_STRIP, stripFor(AvatarState.WALK_LEFT))

    @Test fun walkRightUsesWalkRightStrip() = assertEquals(WALK_RIGHT_STRIP, stripFor(AvatarState.WALK_RIGHT))

    @Test fun standUsesStandStrip() = assertEquals(STAND_STRIP, stripFor(AvatarState.STAND))

    @Test fun sitUsesSitStrip() = assertEquals(SIT_STRIP, stripFor(AvatarState.SIT))

    @Test fun heldUsesHeldStrip() = assertEquals(HELD_STRIP, stripFor(AvatarState.HELD))

    @Test fun askingUsesAskingStrip() = assertEquals(ASKING_STRIP, stripFor(AvatarState.ASKING))

    @Test fun sleepyOverlayUsesSleepyOverlayStrip() = assertEquals(SLEEPY_OVERLAY_STRIP, stripFor(AvatarState.SLEEPY_OVERLAY))

    @Test fun sleepyOverlayIsNotTheChatSleepyStrip() = assertEquals(false, stripFor(AvatarState.SLEEPY_OVERLAY) == SLEEPY_STRIP)

    @Test fun sleepyOverlaySharesTheSitSeatLine() = assertEquals(SIT_SEAT_Y, SLEEPY_OVERLAY_SEAT_Y)

    @Test fun tapAndTurnShipButAreStateless() {
        assertEquals(true, TAP_STRIP in ALL_STRIPS && TURN_STRIP in ALL_STRIPS)
        assertEquals(false, AvatarState.entries.any { stripFor(it) == TAP_STRIP || stripFor(it) == TURN_STRIP })
    }

    @Test fun overlayFrameCounts() {
        assertEquals(5, TURN_STRIP.frames)
        assertEquals(6, TAP_STRIP.frames)
        assertEquals(true, HELD_STRIP.frames in 6..8)
        assertEquals(12, SIT_STRIP.frames)
        assertEquals(8, ASKING_STRIP.frames)
        assertEquals(true, SLEEPY_OVERLAY_STRIP.frames in 10..12)
        assertEquals(true, SLEEPY_OVERLAY_STRIP.fps <= 6)
    }

    @Test fun grabPointIsInsideTheHeldFrame() {
        assertEquals(true, HELD_GRAB_X in 0 until BODY_FRAME_W && HELD_GRAB_Y in 0 until BODY_FRAME_H / 3)
    }

    @Test fun overlayStripsUseBodyFrames() =
        listOf(
            WALK_LEFT_STRIP,
            WALK_RIGHT_STRIP,
            STAND_STRIP,
            SIT_STRIP,
            TURN_STRIP,
            TAP_STRIP,
            HELD_STRIP,
            ASKING_STRIP,
            SLEEPY_OVERLAY_STRIP,
        ).forEach {
            assertEquals(BODY_FRAME_W to BODY_FRAME_H, it.frameW to it.frameH)
        }

    @Test fun walkCyclesHaveEightToTenFrames() =
        listOf(WALK_LEFT_STRIP, WALK_RIGHT_STRIP).forEach {
            assertEquals(true, it.frames in 8..10)
        }

    /** Every strip file (all states plus turn and tap) exists and its PNG size matches frames x frameW by frameH (reads the IHDR header). */
    @Test fun everyStripFileMatchesItsFrameCount() {
        ALL_STRIPS.forEach { strip ->
            val f = File("src/main/assets/${strip.asset}")
            assertNotNull("missing ${strip.asset}", f.takeIf { it.exists() })
            val b = f.readBytes()
            val w =
                ((b[16].toInt() and 0xff) shl 24) or ((b[17].toInt() and 0xff) shl 16) or ((b[18].toInt() and 0xff) shl 8) or
                    (b[19].toInt() and 0xff)
            val h =
                ((b[20].toInt() and 0xff) shl 24) or ((b[21].toInt() and 0xff) shl 16) or ((b[22].toInt() and 0xff) shl 8) or
                    (b[23].toInt() and 0xff)
            assertEquals("${strip.asset} width", strip.frames * strip.frameW, w)
            assertEquals("${strip.asset} height", strip.frameH, h)
        }
    }

    /** avatar_sprites.json lists every shipped strip with the same frame count, fps and frame size as the code. */
    @Test fun spriteJsonMatchesStrips() {
        val json = File("src/main/assets/sprites/avatar_sprites.json").readText()
        ALL_STRIPS.forEach { strip ->
            val file = strip.asset.removePrefix("sprites/")
            val entry = Regex("""\{[^{}]*"file": "${Regex.escape(file)}"[^{}]*\}""").find(json)?.value
            assertNotNull("$file missing from avatar_sprites.json", entry)

            fun field(name: String) =
                Regex(""""$name": (\d+)""")
                    .find(entry!!)
                    ?.groupValues
                    ?.get(1)
                    ?.toInt()
            assertEquals("$file frames", strip.frames, field("frames"))
            assertEquals("$file fps", strip.fps, field("fps"))
            if (strip.frameW != FRAME_W) {
                assertEquals("$file frameWidth", strip.frameW, field("frameWidth"))
                assertEquals("$file frameHeight", strip.frameH, field("frameHeight"))
            }
        }
    }

    /** The json anchors match the code constants (seatY for sit and sleepy_overlay, grabX/grabY for held). */
    @Test fun spriteJsonAnchorsMatchConstants() {
        val json = File("src/main/assets/sprites/avatar_sprites.json").readText()

        fun entry(file: String) = Regex("""\{[^{}]*"file": "${Regex.escape(file)}"[^{}]*\}""").find(json)!!.value

        fun field(
            e: String,
            name: String,
        ) = Regex(""""$name": (\d+)""")
            .find(e)
            ?.groupValues
            ?.get(1)
            ?.toInt()
        assertEquals(SIT_SEAT_Y, field(entry("avatar_sit.png"), "seatY"))
        assertEquals(HELD_GRAB_X, field(entry("avatar_held.png"), "grabX"))
        assertEquals(HELD_GRAB_Y, field(entry("avatar_held.png"), "grabY"))
        assertEquals(SLEEPY_OVERLAY_SEAT_Y, field(entry("avatar_sleepy_overlay.png"), "seatY"))
    }

    /** The whole overlay set stays small (budget ~400 KB). */
    @Test fun overlaySetStaysUnderBudget() {
        val overlay =
            listOf(
                WALK_LEFT_STRIP,
                WALK_RIGHT_STRIP,
                TURN_STRIP,
                STAND_STRIP,
                SIT_STRIP,
                TAP_STRIP,
                HELD_STRIP,
                ASKING_STRIP,
                SLEEPY_OVERLAY_STRIP,
            )
        val bytes = overlay.sumOf { File("src/main/assets/${it.asset}").length() }
        assertEquals("overlay set is $bytes bytes", true, bytes < 400L * 1024)
    }
}
