package com.kokannadian.companion.app.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster

/**
 * The launcher entries: one manifest `<activity-alias>` per companion, all targeting MainActivity, each with that
 * companion's icon. Only [DEFAULT] (Maya) is enabled in the manifest; [LauncherIcons] keeps exactly one enabled.
 * Class names are under the namespace (com.kokannadian.companion), not the applicationId, so they don't change
 * with Ko's launch decision #4.
 */
object LauncherAliases {
    private const val PREFIX = "com.kokannadian.companion.app."
    const val MAYA = PREFIX + "LauncherMaya"
    const val ADULT_WOMAN = PREFIX + "LauncherAdultWoman"
    const val YOUNG_MAN = PREFIX + "LauncherYoungMan"
    const val ADULT_MAN = PREFIX + "LauncherAdultMan"
    const val DEFAULT = MAYA

    /** Alias per roster id. */
    val byCompanion: Map<String, String> =
        mapOf(
            CompanionRoster.MAYA to MAYA,
            CompanionRoster.ADULT_WOMAN to ADULT_WOMAN,
            CompanionRoster.YOUNG_MAN to YOUNG_MAN,
            CompanionRoster.ADULT_MAN to ADULT_MAN,
        )

    /** Every alias, default first. */
    val all: List<String> = listOf(MAYA, ADULT_WOMAN, YOUNG_MAN, ADULT_MAN)

    /** [profile]'s alias, or Maya's when it's gated ([canUse] false: no own art yet) or unknown. */
    fun forCompanion(
        profile: CompanionProfile,
        canUse: (CompanionProfile) -> Boolean = CompanionRoster::isSelectable,
    ): String = profile.takeIf(canUse)?.let { byCompanion[it.id] } ?: DEFAULT
}

/** Reads and sets one launcher alias's enabled state. Either may throw a RuntimeException (device policy, binder). */
interface LauncherComponents {
    fun isEnabled(alias: String): Boolean

    fun setEnabled(
        alias: String,
        enabled: Boolean,
    )
}

/** [LauncherComponents] on this app's PackageManager. Never kills the app (DONT_KILL_APP). */
class PackageManagerLauncherComponents(
    context: Context,
) : LauncherComponents {
    private val pm: PackageManager = context.packageManager
    private val pkg: String = context.packageName

    override fun isEnabled(alias: String): Boolean =
        when (pm.getComponentEnabledSetting(ComponentName(pkg, alias))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            // Never set: the manifest's android:enabled, true only for the default (Maya) alias.
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> alias == LauncherAliases.DEFAULT
            else -> false
        }

    override fun setEnabled(
        alias: String,
        enabled: Boolean,
    ) {
        val state = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        pm.setComponentEnabledSetting(ComponentName(pkg, alias), state, PackageManager.DONT_KILL_APP)
    }
}

/**
 * Switches the launcher icon to the selected companion's alias, only when the user has confirmed it on
 * [LauncherIconCard] (never silently). Gated companions map to Maya's alias, so with the roster gate (Maya only)
 * nothing ever switches. Nothing is logged (R14).
 *
 * @param canUse the roster gate; tests pass `{ true }` to switch to the placeholder companions.
 */
class LauncherIcons(
    private val components: LauncherComponents,
    private val canUse: (CompanionProfile) -> Boolean = CompanionRoster::isSelectable,
) {
    constructor(context: Context) : this(PackageManagerLauncherComponents(context.applicationContext))

    /** Each alias's enabled state, or null if PackageManager can't be read. */
    private fun states(): Map<String, Boolean>? =
        try {
            LauncherAliases.all.associateWith { components.isEnabled(it) }
        } catch (e: RuntimeException) {
            null
        }

    /**
     * The alias the launcher shows: the enabled one (the first, in roster order, if a switch was cut short), or the
     * default when none is enabled or the state can't be read.
     */
    fun current(): String = states()?.entries?.firstOrNull { it.value }?.key ?: LauncherAliases.DEFAULT

    /** The alias [profile] should have. */
    fun target(profile: CompanionProfile): String = LauncherAliases.forCompanion(profile, canUse)

    /** True when [profile]'s icon isn't the one the launcher shows: ask the user before [switchTo]. */
    fun needsSwitch(profile: CompanionProfile): Boolean = target(profile) != current()

    /**
     * After the user confirmed: enables [profile]'s alias first, then disables every other, so the launcher always has
     * at least one entry. Returns true when only that alias is enabled. On any PackageManager failure every alias goes
     * back to how it was (previously enabled ones first) and false is returned: the current icon stays.
     */
    fun switchTo(profile: CompanionProfile): Boolean {
        val target = target(profile)
        val before = states() ?: return false
        if (before.filterValues { it }.keys == setOf(target)) return true
        return try {
            if (before[target] != true) components.setEnabled(target, true)
            before.filter { (alias, on) -> on && alias != target }.keys.forEach { components.setEnabled(it, false) }
            true
        } catch (e: RuntimeException) {
            restore(before)
            false
        }
    }

    private fun restore(before: Map<String, Boolean>) {
        val (on, off) = before.entries.partition { it.value }
        (on + off).forEach { (alias, enabled) ->
            try {
                components.setEnabled(alias, enabled)
            } catch (e: RuntimeException) {
                // Best effort: whatever could be restored is; an alias that was on stays reachable first.
            }
        }
    }
}
