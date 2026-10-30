package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.companion.AvatarSets

/**
 * One companion's overlay art: the clip for every [AvatarState] plus the stateless turn and tap clips. Every set
 * follows the same art contract as Maya's (192x256 body frames, feet at y=250, centre x=96, seat line y=155, grab
 * point (96,48)), so the overlay's geometry in [OverlaySprites] holds for all of them.
 */
class OverlaySpriteSet internal constructor(
    /** An [AvatarSets] id. */
    val id: String,
    private val byState: Map<AvatarState, OverlayClip>,
    val turnToRight: OverlayClip,
    val turnToLeft: OverlayClip,
    val tap: OverlayClip,
) {
    /** The looping clip for [state]. */
    fun forState(state: AvatarState): OverlayClip = byState.getValue(state)

    override fun toString(): String = "OverlaySpriteSet($id)"
}

/**
 * Avatar-set lookup for the overlay. Only Maya's set ships today; when Art lands another companion's strips, add its
 * [OverlaySpriteSet] to [registered] (and its id to [AvatarSets.BUNDLED]) and the overlay picks it up.
 */
object OverlaySpriteSets {
    val MAYA: OverlaySpriteSet =
        OverlaySpriteSet(
            id = AvatarSets.MAYA,
            byState = AvatarState.entries.associateWith(OverlaySprites::forState),
            turnToRight = OverlaySprites.TURN_TO_RIGHT,
            turnToLeft = OverlaySprites.TURN_TO_LEFT,
            tap = OverlaySprites.TAP,
        )

    private val registered: Map<String, OverlaySpriteSet> = listOf(MAYA).associateBy { it.id }

    /** Set ids that have overlay art in this build. */
    val ids: Set<String> get() = registered.keys

    /** The set with [setId], or Maya's for an unknown/null id. */
    fun forSet(setId: String?): OverlaySpriteSet = registered[setId] ?: MAYA

    /** The set for the companion with [companionId] (roster id); falls back to Maya's set (unknown id, no art yet). */
    fun forCompanion(companionId: String?): OverlaySpriteSet =
        forSet(
            AvatarSets.forCompanion(
                companionId,
                bundled =
                    AvatarSets.BUNDLED intersect ids,
            ),
        )
}
