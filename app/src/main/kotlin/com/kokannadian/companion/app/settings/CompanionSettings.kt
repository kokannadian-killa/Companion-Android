package com.kokannadian.companion.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.CompanionStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.companionSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "companion_settings")

/** Everything the chat needs to build the active companion's system prompt. */
data class ActiveCompanion(
    val profile: CompanionProfile,
    val name: String,
    val style: CompanionStyle,
    val flirting: Boolean,
)

/**
 * User settings persisted with Preferences DataStore: the selected companion, a separate rename per companion,
 * the style sliders and the flirting toggle (off by default).
 *
 * Migration: before the roster, Maya's rename lived in the `companion_name` key. It is still read as Maya's name
 * until [migrateLegacyName] (called at app start) or a new Maya rename moves it to `companion_name_maya`.
 */
class CompanionSettings(
    private val store: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.companionSettingsStore)

    /** The selected companion; Maya until the user picks another. Unknown stored ids fall back to Maya. */
    val selectedCompanion: Flow<CompanionProfile> = store.data.map { selected(it) }.distinctUntilChanged()

    /** The selected companion's name (its default until the user renames it). Invalid stored values fall back. */
    val companionName: Flow<String> = store.data.map { nameOf(it, selected(it)) }.distinctUntilChanged()

    /** [id]'s name (each companion keeps its own rename). */
    fun nameFor(id: String): Flow<String> = store.data.map { nameOf(it, CompanionRoster.byId(id)) }.distinctUntilChanged()

    /** Every companion's current name, keyed by id (for the picker). */
    val names: Flow<Map<String, String>> =
        store.data.map { p -> CompanionRoster.all.associate { it.id to nameOf(p, it) } }.distinctUntilChanged()

    val style: Flow<CompanionStyle> = store.data.map { styleOf(it) }.distinctUntilChanged()

    /** Opt-in flirting; false until the user turns it on in Settings. */
    val flirting: Flow<Boolean> = store.data.map { it[FLIRTING] ?: false }.distinctUntilChanged()

    val active: Flow<ActiveCompanion> =
        store.data
            .map { p ->
                val profile = selected(p)
                ActiveCompanion(profile, nameOf(p, profile), styleOf(p), p[FLIRTING] ?: false)
            }.distinctUntilChanged()

    /** Selects a companion. Returns false (nothing saved) for an id that isn't in the roster. */
    suspend fun selectCompanion(id: String): Boolean {
        val profile = CompanionRoster.find(id) ?: return false
        store.edit { it[SELECTED] = profile.id }
        return true
    }

    /** Renames the selected companion. Returns the cleaned name, or null (nothing saved) if it's rejected. */
    suspend fun setCompanionName(raw: String): String? {
        var saved: String? = null
        store.edit { p ->
            saved = rename(p, selected(p), raw)
        }
        return saved
    }

    /** Renames companion [id] only. Returns the cleaned name, or null (nothing saved) for a bad name or unknown id. */
    suspend fun setCompanionName(
        id: String,
        raw: String,
    ): String? {
        val profile = CompanionRoster.find(id) ?: return null
        var saved: String? = null
        store.edit { saved = rename(it, profile, raw) }
        return saved
    }

    /** The selected companion back to its default name. */
    suspend fun resetCompanionName() {
        store.edit { resetName(it, selected(it).id) }
    }

    suspend fun resetCompanionName(id: String) {
        store.edit { resetName(it, id) }
    }

    suspend fun setStyle(style: CompanionStyle) {
        store.edit {
            it[CONCISE] = style.concise
            it[CALM] = style.calm
        }
    }

    suspend fun setFlirting(enabled: Boolean) {
        store.edit { it[FLIRTING] = enabled }
    }

    /** Moves a pre-roster Maya rename (`companion_name`) to Maya's own key. Safe to call every start. */
    suspend fun migrateLegacyName() {
        store.edit { p ->
            val legacy = p[LEGACY_NAME] ?: return@edit
            if (p[nameKey(CompanionRoster.MAYA)] == null) PersonaPrompt.validateName(legacy)?.let { p[nameKey(CompanionRoster.MAYA)] = it }
            p.remove(LEGACY_NAME)
        }
    }

    private fun selected(p: Preferences) = CompanionRoster.byId(p[SELECTED])

    private fun nameOf(
        p: Preferences,
        profile: CompanionProfile,
    ): String {
        val stored = p[nameKey(profile.id)] ?: if (profile.id == CompanionRoster.MAYA) p[LEGACY_NAME] else null
        return PersonaPrompt.sanitizeName(stored, profile.defaultName)
    }

    private fun styleOf(p: Preferences) = CompanionStyle.of(p[CONCISE] ?: CompanionStyle.NEUTRAL, p[CALM] ?: CompanionStyle.NEUTRAL)

    private fun rename(
        p: androidx.datastore.preferences.core.MutablePreferences,
        profile: CompanionProfile,
        raw: String,
    ): String? {
        val name = PersonaPrompt.validateName(raw) ?: return null
        p[nameKey(profile.id)] = name
        if (profile.id == CompanionRoster.MAYA) p.remove(LEGACY_NAME)
        return name
    }

    private fun resetName(
        p: androidx.datastore.preferences.core.MutablePreferences,
        id: String,
    ) {
        p.remove(nameKey(id))
        if (id == CompanionRoster.MAYA) p.remove(LEGACY_NAME)
    }

    internal companion object {
        /** Pre-roster key for Maya's rename; read as a fallback and migrated. */
        val LEGACY_NAME = stringPreferencesKey("companion_name")
        val SELECTED = stringPreferencesKey("selected_companion")
        val CONCISE = intPreferencesKey("style_concise")
        val CALM = intPreferencesKey("style_calm")
        val FLIRTING = booleanPreferencesKey("flirting_enabled")

        fun nameKey(id: String) = stringPreferencesKey("companion_name_$id")
    }
}
