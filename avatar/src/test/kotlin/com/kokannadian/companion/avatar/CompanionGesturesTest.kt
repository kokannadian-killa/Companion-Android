package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CompanionGesturesTest {
    private val shippedTable = GestureAssetTable.parse(File("src/main/assets", GestureAssetTable.ASSET).readText())
    private val allAssets: (String) -> Boolean = { true }
    private val gateOpen: (com.kokannadian.companion.core.companion.CompanionProfile) -> Boolean = { true }
    private val others = CompanionRoster.all.filter { it.avatarSetId != AvatarSets.MAYA }

    /** Built-in Maya strips as they were before per-companion resolution (asset, frames, fps, frame size). */
    private val mayaBefore =
        mapOf(
            Gesture.IDLE to SpriteStrip("sprites/avatar_idle.png", 12, 8),
            Gesture.TALK to SpriteStrip("sprites/avatar_talk.png", 8, 10),
            Gesture.WAVE to SpriteStrip("sprites/avatar_wave.png", 12, 10),
            Gesture.THINK to SpriteStrip("sprites/avatar_think.png", 12, 6),
            Gesture.CELEBRATE to SpriteStrip("sprites/avatar_celebrate.png", 10, 12),
            Gesture.ASKING to SpriteStrip("sprites/avatar_asking.png", 8, 8, BODY_FRAME_W, BODY_FRAME_H),
            Gesture.CONCERNED to SpriteStrip("sprites/avatar_concerned.png", 10, 8),
        )

    @Test fun everyCompanionHasAnIdForEveryGesture() {
        assertEquals(listOf("idle", "talk", "wave", "think", "celebrate", "asking", "concerned"), Gesture.entries.map { it.key })
        CompanionRoster.all.forEach { p ->
            Gesture.entries.forEach { g -> assertEquals("${p.avatarSetId}/${g.key}", GestureIds.forCompanion(p.id, g)) }
        }
        val ids = CompanionRoster.all.flatMap { p -> Gesture.entries.map { GestureIds.forCompanion(p.id, it) } }
        assertEquals("ids are unique", ids.size, ids.toSet().size)
    }

    @Test fun shippedTableListsEveryGatedCompanionsGesturesWithNoArtYet() {
        val expected = others.flatMap { p -> Gesture.entries.map { GestureIds.of(p.avatarSetId, it) } }.toSet()
        assertEquals(expected, shippedTable.ids)
        expected.forEach { assertNull("no unapproved art wired: $it", shippedTable.strip(it)) }
    }

    @Test fun everyGestureResolvesToAnIdForEveryCompanion() {
        CompanionRoster.all.forEach { p ->
            Gesture.entries.forEach { g ->
                val state = AvatarState.entries.first { Gesture.forState(it) == g }
                val r = CompanionGestures.resolve(state, p.id, shippedTable, allAssets, gateOpen)
                assertEquals(GestureIds.of(p.avatarSetId, g), r.id)
            }
        }
    }

    @Test fun mayaResolvesExactlyAsBefore() {
        listOf(CompanionRoster.MAYA, null, "", "no_such_companion").forEach { id ->
            AvatarState.entries.forEach { state ->
                val r = CompanionGestures.resolve(state, id, shippedTable, allAssets, gateOpen)
                assertSame("$id $state", stripFor(state), r.strip)
                assertFalse(r.fallback)
            }
        }
        Gesture.entries.forEach { g ->
            AvatarState.entries.filter { Gesture.forState(it) == g }.forEach { assertEquals(mayaBefore.getValue(g), stripFor(it)) }
        }
    }

    @Test fun mayaIgnoresTheTableEvenIfItHadMayaEntries() {
        val table = GestureAssetTable.parse("maya/wave = gestures/x/wave.png 4 4 128 192")
        assertSame(
            stripFor(AvatarState.WAVE),
            CompanionGestures.resolve(AvatarState.WAVE, CompanionRoster.MAYA, table, allAssets, gateOpen).strip,
        )
    }

    @Test fun gateClosedMeansNoChange() {
        val table =
            GestureAssetTable.parse(
                others.joinToString("\n") {
                    "${it.avatarSetId}/wave = gestures/${it.avatarSetId}/wave.png 4 4 128 192"
                },
            )
        others.forEach { p ->
            assertFalse("${p.id} is still gated", CompanionRoster.isSelectable(p))
            AvatarState.entries.forEach { state ->
                // the real gate (default parameter), with art present in the table
                assertSame("${p.id} $state", stripFor(state), CompanionGestures.resolve(state, p.id, table, allAssets).strip)
            }
        }
    }

    @Test fun gateOpenWithArtUsesTheCompanionsStrip() {
        val juno = CompanionRoster.ADULT_WOMAN
        val table = GestureAssetTable.parse("adult_woman/wave = gestures/adult_woman/wave.png 14 12 128 192")
        val r = CompanionGestures.resolve(AvatarState.WAVE, juno, table, allAssets, gateOpen)
        assertEquals("adult_woman/wave", r.id)
        assertEquals(SpriteStrip("gestures/adult_woman/wave.png", 14, 12, 128, 192), r.strip)
        assertFalse(r.fallback)
    }

    @Test fun missingAssetFallsBackToMayasStripForTheSameState() {
        val table = GestureAssetTable.parse("adult_man/think = gestures/adult_man/think.png 14 12 128 192")
        others.forEach { p ->
            AvatarState.entries.forEach { state ->
                // empty table entry, no entry, or listed but not in the APK
                listOf(
                    shippedTable to allAssets,
                    GestureAssetTable.EMPTY to allAssets,
                    table to { _: String ->
                        false
                    },
                ).forEach { (t, exists) ->
                    val r = CompanionGestures.resolve(state, p.id, t, exists, gateOpen)
                    assertSame("${p.id} $state", stripFor(state), r.strip)
                    assertTrue(r.fallback)
                }
            }
        }
    }

    @Test fun malformedEntriesCountAsMissing() {
        val t =
            GestureAssetTable.parse(
                """
                # comment
                adult_woman/idle = gestures/a.png 12 8
                adult_woman/talk = gestures/a.png x 8 128 192
                adult_woman/wave = gestures/a.png 0 8 128 192
                adult_woman/think = ../secret.png 12 8 128 192
                no equals sign
                adult_woman/asking = gestures/ok.png 8 8 128 192
                """.trimIndent(),
            )
        listOf("idle", "talk", "wave", "think").forEach { assertNull(it, t.strip("adult_woman/$it")) }
        assertEquals(SpriteStrip("gestures/ok.png", 8, 8, 128, 192), t.strip("adult_woman/asking"))
    }

    @Test fun bodyPosesHaveNoGestureAndKeepMayasStrips() {
        val body =
            listOf(
                AvatarState.WALK_LEFT,
                AvatarState.WALK_RIGHT,
                AvatarState.SIT,
                AvatarState.STAND,
                AvatarState.HELD,
                AvatarState.SLEEPY,
                AvatarState.SLEEPY_OVERLAY,
            )
        body.forEach { s ->
            assertNull(Gesture.forState(s))
            others.forEach { p -> assertSame(stripFor(s), CompanionGestures.resolve(s, p.id, shippedTable, allAssets, gateOpen).strip) }
        }
    }
}
