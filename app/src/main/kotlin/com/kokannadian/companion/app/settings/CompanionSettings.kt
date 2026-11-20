package com.kokannadian.companion.app.settings

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.CompanionStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * File `companion_settings.preferences_pb`. An unreadable file (damaged, truncated) is replaced by an empty one
 * ([CompanionSettings.corruptionHandler]): every setting reads as its default (Maya, her default name and style,
 * flirting off) instead of the read throwing at every launch.
 */
private val Context.companionSettingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "companion_settings",
    corruptionHandler = CompanionSettings.corruptionHandler(),
)

/** Everything the chat needs to build the active companion's system prompt. */
data class ActiveCompanion(
    val profile: CompanionProfile,
    val name: String,
    val style: CompanionStyle,
    val flirting: Boolean,
)

/**
 * User settings persisted locally with Preferences DataStore (no network): the selected companion, a separate rename
 * per companion, separate style sliders per companion (each starting at [CompanionProfile.defaultStyle]) and the
 * flirting toggle (one app-wide opt-in, off by default; the style sliders never turn it on).
 *
 * Migration: before the roster, Maya's rename lived in the `companion_name` key. It is still read as Maya's name
 * until [migrateLegacyName] (called at app start) or a new Maya rename moves it to `companion_name_maya`.
 * Before per-companion styles, one pair of sliders (`style_concise` / `style_calm`) applied to everyone;
 * [migrateLegacyStyle] gives those values to the companion selected at that time and drops the old keys.
 *
 * Roster gate: only companions [canSelect] allows (default [CompanionRoster.isSelectable]: their own art ships; Maya
 * only today) can be selected, and a saved selection that isn't selectable (a tester who picked Juno, Kai or Rowan
 * before the gate) reads as Maya. The stored id is left as is; it simply isn't honoured while that companion is gated.
 *
 * @param canSelect the gate; tests pass `{ true }` to exercise per-companion storage as if every companion's art shipped.
 */
class CompanionSettings(
    private val store: DataStore<Preferences>,
    private val canSelect: (CompanionProfile) -> Boolean = CompanionRoster::isSelectable,
) {
    constructor(context: Context) : this(context.applicationContext.companionSettingsStore)

    /**
     * [store]'s data with a read failure ([IOException], e.g. the file can't be read) as empty preferences, so every
     * setting reads as its default (Maya, flirting off) instead of the flow throwing into a screen's collectAsState.
     * The corruption handler covers a damaged file; this covers the other I/O errors. Nothing is logged (R14).
     */
    private val data: Flow<Preferences> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    /**
     * [store].edit that never throws an [IOException] (e.g. no space left on the device): the write is skipped, the
     * stored values stay as they were, and false is returned. The screens call these from coroutines with no handler.
     */
    private suspend fun edit(transform: suspend (MutablePreferences) -> Unit): Boolean =
        try {
            store.edit(transform)
            true
        } catch (e: IOException) {
            false
        }

    /** The selected companion; Maya until the user picks another. Unknown or gated stored ids fall back to Maya. */
    val selectedCompanion: Flow<CompanionProfile> = data.map { selected(it) }.distinctUntilChanged()

    /** The selected companion's name (its default until the user renames it). Invalid stored values fall back. */
    val companionName: Flow<String> = data.map { nameOf(it, selected(it)) }.distinctUntilChanged()

    /** [id]'s name (each companion keeps its own rename). */
    fun nameFor(id: String): Flow<String> = data.map { nameOf(it, CompanionRoster.byId(id)) }.distinctUntilChanged()

    /** Every companion's current name, keyed by id (for the picker). */
    val names: Flow<Map<String, String>> =
        data.map { p -> CompanionRoster.all.associate { it.id to nameOf(p, it) } }.distinctUntilChanged()

    /** The selected companion's style (its own saved sliders, or its research default). */
    val style: Flow<CompanionStyle> = data.map { styleOf(it, selected(it)) }.distinctUntilChanged()

    /** [id]'s style; each companion keeps its own. */
    fun styleFor(id: String): Flow<CompanionStyle> = data.map { styleOf(it, CompanionRoster.byId(id)) }.distinctUntilChanged()

    /** Every companion's current style, keyed by id. */
    val styles: Flow<Map<String, CompanionStyle>> =
        data.map { p -> CompanionRoster.all.associate { it.id to styleOf(p, it) } }.distinctUntilChanged()

    /** Opt-in flirting; false until the user turns it on in Settings. */
    val flirting: Flow<Boolean> = data.map { it[FLIRTING] ?: false }.distinctUntilChanged()

    val active: Flow<ActiveCompanion> =
        data
            .map { p ->
                val profile = selected(p)
                ActiveCompanion(profile, nameOf(p, profile), styleOf(p, profile), p[FLIRTING] ?: false)
            }.distinctUntilChanged()

    /**
     * Selects a companion. Returns false (nothing saved) for an id that isn't in the roster or isn't selectable (gated),
     * or when the write fails.
     */
    suspend fun selectCompanion(id: String): Boolean {
        val profile = CompanionRoster.find(id)?.takeIf(canSelect) ?: return false
        return edit { it[SELECTED] = profile.id }
    }

    /** Renames the selected companion. Returns the cleaned name, or null (nothing saved) if it's rejected or the write fails. */
    suspend fun setCompanionName(raw: String): String? {
        var saved: String? = null
        val written =
            edit { p ->
                saved = rename(p, selected(p), raw)
            }
        return saved.takeIf { written }
    }

    /** Renames companion [id] only. Returns the cleaned name, or null (nothing saved) for a bad name or unknown id. */
    suspend fun setCompanionName(
        id: String,
        raw: String,
    ): String? {
        val profile = CompanionRoster.find(id) ?: return null
        var saved: String? = null
        val written = edit { saved = rename(it, profile, raw) }
        return saved.takeIf { written }
    }

    /** The selected companion back to its default name. */
    suspend fun resetCompanionName() {
        edit { resetName(it, selected(it).id) }
    }

    suspend fun resetCompanionName(id: String) {
        edit { resetName(it, id) }
    }

    /** Saves [style] for the selected companion only. */
    suspend fun setStyle(style: CompanionStyle) {
        edit { putStyle(it, selected(it).id, style) }
    }

    /** Saves [style] for companion [id] only. Returns false (nothing saved) for an unknown id. */
    suspend fun setStyle(
        id: String,
        style: CompanionStyle,
    ): Boolean {
        val profile = CompanionRoster.find(id) ?: return false
        return edit { putStyle(it, profile.id, style) }
    }

    /** Changes the selected companion's style in one atomic edit (so a quick switch can't save onto the wrong one). */
    suspend fun updateStyle(transform: (CompanionStyle) -> CompanionStyle) {
        edit { p ->
            val profile = selected(p)
            putStyle(p, profile.id, transform(styleOf(p, profile)))
        }
    }

    /** Puts the selected companion's sliders back to its default. */
    suspend fun resetStyle() {
        edit { p ->
            val id = selected(p).id
            p.remove(conciseKey(id))
            p.remove(calmKey(id))
        }
    }

    /** Gives the pre-roster global sliders to the companion selected now (unless it has its own). Safe every start. */
    suspend fun migrateLegacyStyle() {
        edit { p ->
            if (p[LEGACY_CONCISE] == null && p[LEGACY_CALM] == null) return@edit
            val profile = selected(p)
            if (p[conciseKey(profile.id)] == null && p[calmKey(profile.id)] == null) {
                val d = profile.defaultStyle
                putStyle(p, profile.id, CompanionStyle.of(p[LEGACY_CONCISE] ?: d.concise, p[LEGACY_CALM] ?: d.calm))
            }
            p.remove(LEGACY_CONCISE)
            p.remove(LEGACY_CALM)
        }
    }

    suspend fun setFlirting(enabled: Boolean) {
        edit { it[FLIRTING] = enabled }
    }

    /** Moves a pre-roster Maya rename (`companion_name`) to Maya's own key. Safe to call every start. */
    suspend fun migrateLegacyName() {
        edit { p ->
            val legacy = p[LEGACY_NAME] ?: return@edit
            if (p[nameKey(CompanionRoster.MAYA)] == null) PersonaPrompt.validateName(legacy)?.let { p[nameKey(CompanionRoster.MAYA)] = it }
            p.remove(LEGACY_NAME)
        }
    }

    private fun selected(p: Preferences) = CompanionRoster.find(p[SELECTED])?.takeIf(canSelect) ?: CompanionRoster.default

    private fun nameOf(
        p: Preferences,
        profile: CompanionProfile,
    ): String {
        val stored = p[nameKey(profile.id)] ?: if (profile.id == CompanionRoster.MAYA) p[LEGACY_NAME] else null
        return PersonaPrompt.sanitizeName(stored, profile.defaultName)
    }

    private fun styleOf(
        p: Preferences,
        profile: CompanionProfile,
    ): CompanionStyle {
        val d = profile.defaultStyle
        return CompanionStyle.of(p[conciseKey(profile.id)] ?: d.concise, p[calmKey(profile.id)] ?: d.calm)
    }

    private fun putStyle(
        p: MutablePreferences,
        id: String,
        style: CompanionStyle,
    ) {
        p[conciseKey(id)] = style.concise
        p[calmKey(id)] = style.calm
    }

    private fun rename(
        p: MutablePreferences,
        profile: CompanionProfile,
        raw: String,
    ): String? {
        val name = PersonaPrompt.validateName(raw) ?: return null
        p[nameKey(profile.id)] = name
        if (profile.id == CompanionRoster.MAYA) p.remove(LEGACY_NAME)
        return name
    }

    private fun resetName(
        p: MutablePreferences,
        id: String,
    ) {
        p.remove(nameKey(id))
        if (id == CompanionRoster.MAYA) p.remove(LEGACY_NAME)
    }

    internal companion object {
        /**
         * For the settings DataStore: a [CorruptionException] replaces the file with empty preferences, so every value
         * reads as its default (Maya, her default name and style, flirting off). Nothing is logged (the app logs nothing,
         * STORE.md §6.3 R14); [onCorruption] is for tests and never sees the file's contents.
         */
        fun corruptionHandler(onCorruption: (CorruptionException) -> Unit = {}): ReplaceFileCorruptionHandler<Preferences> =
            ReplaceFileCorruptionHandler { e ->
                onCorruption(e)
                emptyPreferences()
            }

        /** Pre-roster key for Maya's rename; read as a fallback and migrated. */
        val LEGACY_NAME = stringPreferencesKey("companion_name")
        val SELECTED = stringPreferencesKey("selected_companion")

        /** Pre-roster global sliders; read only by [migrateLegacyStyle]. */
        val LEGACY_CONCISE = intPreferencesKey("style_concise")
        val LEGACY_CALM = intPreferencesKey("style_calm")
        val FLIRTING = booleanPreferencesKey("flirting_enabled")

        fun nameKey(id: String) = stringPreferencesKey("companion_name_$id")

        fun conciseKey(id: String) = intPreferencesKey("style_concise_$id")

        fun calmKey(id: String) = intPreferencesKey("style_calm_$id")
    }
}
