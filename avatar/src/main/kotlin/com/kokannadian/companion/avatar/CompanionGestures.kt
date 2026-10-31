package com.kokannadian.companion.avatar

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster

/** The seven chat gestures every companion's art set provides (design/roster-gestures/ uses the same keys). */
enum class Gesture(
    val key: String,
) {
    IDLE("idle"),
    TALK("talk"),
    WAVE("wave"),
    THINK("think"),
    CELEBRATE("celebrate"),
    ASKING("asking"),
    CONCERNED("concerned"),
    ;

    companion object {
        /** The gesture behind [state], mirroring [stripFor]'s grouping; null for overlay-only body poses (walk, sit, ...). */
        fun forState(state: AvatarState): Gesture? =
            when (state) {
                AvatarState.IDLE, AvatarState.LISTENING -> IDLE
                AvatarState.TALKING -> TALK
                AvatarState.WAVE -> WAVE
                AvatarState.THINKING -> THINK
                AvatarState.CELEBRATE, AvatarState.HAPPY -> CELEBRATE
                AvatarState.ASKING -> ASKING
                AvatarState.CONCERNED, AvatarState.CONFUSED -> CONCERNED
                else -> null
            }
    }
}

/**
 * Swappable gesture asset ids: `<avatarSetId>/<gesture key>`, e.g. `adult_woman/wave`. The id never names a file or
 * a display name, so new art (or final companion names) drops in by editing [GestureAssetTable.ASSET], not code.
 */
object GestureIds {
    fun of(
        avatarSetId: String,
        gesture: Gesture,
    ): String = "$avatarSetId/${gesture.key}"

    /** The id for [companionId]'s [gesture]; unknown or blank ids use the default companion (Maya), like [CompanionRoster.byId]. */
    fun forCompanion(
        companionId: String?,
        gesture: Gesture,
    ): String = of(CompanionRoster.byId(companionId).avatarSetId, gesture)
}

/**
 * Gesture id -> sprite strip, read from [ASSET] (assets/gestures/gesture_assets.properties). One entry per line:
 * `id = asset frames fps frameW frameH` (a horizontal strip under assets/). An entry with no value, a malformed value or
 * no entry at all means "no art yet", and the resolver falls back (see [CompanionGestures]). Maya is never read from
 * here: her gestures are the built-in strips in AvatarView.kt, unchanged.
 */
class GestureAssetTable internal constructor(
    private val entries: Map<String, SpriteStrip?>,
) {
    /** Every id listed in the table, with or without art. */
    val ids: Set<String> get() = entries.keys

    /** The strip for [id], or null when the table has no art for it. */
    internal fun strip(id: String): SpriteStrip? = entries[id]

    companion object {
        const val ASSET = "gestures/gesture_assets.properties"

        val EMPTY = GestureAssetTable(emptyMap())

        /** Parses the table text; never throws (bad lines become "no art"). Later lines win. */
        fun parse(text: String): GestureAssetTable {
            val map = LinkedHashMap<String, SpriteStrip?>()
            text.lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
                val eq = line.indexOf('=')
                if (eq <= 0) return@forEach
                val id = line.substring(0, eq).trim()
                map[id] = parseStrip(line.substring(eq + 1).trim())
            }
            return GestureAssetTable(map)
        }

        private fun parseStrip(value: String): SpriteStrip? {
            val parts = value.split(Regex("\\s+")).filter(String::isNotEmpty)
            if (parts.size != 5) return null
            val nums = parts.drop(1).map { it.toIntOrNull() ?: return null }
            if (nums.any { it <= 0 } || parts[0].contains("..")) return null
            return SpriteStrip(parts[0], frames = nums[0], fps = nums[1], frameW = nums[2], frameH = nums[3])
        }
    }
}

/** How a gesture was resolved. [fallback] is true when Maya's strip was used in place of the companion's own. */
data class GestureResolution internal constructor(
    val id: String?,
    internal val strip: SpriteStrip,
    val fallback: Boolean,
) {
    val asset: String get() = strip.asset
}

/**
 * Per-companion gesture resolution, layered behind the existing pose mapping ([stripFor]) and the existing roster
 * gate ([CompanionRoster.isSelectable], i.e. [CompanionProfile.hasOwnArt]):
 *
 * - Maya (and any unknown/blank id): exactly [stripFor], the shipped sprites. The table is not consulted.
 * - A companion behind the gate (today Juno, Kai, Rowan): exactly [stripFor] as well, so nothing changes until the
 *   gate opens for it.
 * - A companion through the gate: its gesture's id is looked up in the [GestureAssetTable]; if the entry has no art
 *   or the asset isn't in the APK, it falls back to Maya's strip for the same state (today's behaviour). Body poses
 *   (walk, sit, held, ...) always use Maya's strips.
 */
object CompanionGestures {
    fun resolve(
        state: AvatarState,
        companionId: String?,
        table: GestureAssetTable,
        assetExists: (String) -> Boolean,
        gateOpen: (CompanionProfile) -> Boolean = CompanionRoster::isSelectable,
    ): GestureResolution {
        val maya = stripFor(state)
        val gesture = Gesture.forState(state)
        val profile = CompanionRoster.find(companionId)
        if (profile == null || profile.avatarSetId == AvatarSets.MAYA || !gateOpen(profile)) {
            return GestureResolution(gesture?.let { GestureIds.of(AvatarSets.MAYA, it) }, maya, fallback = false)
        }
        gesture ?: return GestureResolution(null, maya, fallback = true)
        val id = GestureIds.of(profile.avatarSetId, gesture)
        val own = table.strip(id)?.takeIf { assetExists(it.asset) }
        return if (own != null) GestureResolution(id, own, fallback = false) else GestureResolution(id, maya, fallback = true)
    }
}
