package com.kokannadian.companion.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kokannadian.companion.chat.PersonaPrompt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.companionSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "companion_settings")

/** User settings persisted with Preferences DataStore. */
class CompanionSettings(
    private val store: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.companionSettingsStore)

    /** The companion's name; "Maya" until the user renames her. Invalid stored values fall back to the default. */
    val companionName: Flow<String> = store.data.map { PersonaPrompt.sanitizeName(it[COMPANION_NAME]) }

    /** Saves a new name. Returns the cleaned name, or null (nothing saved) if [PersonaPrompt.validateName] rejects it. */
    suspend fun setCompanionName(raw: String): String? {
        val name = PersonaPrompt.validateName(raw) ?: return null
        store.edit { it[COMPANION_NAME] = name }
        return name
    }

    /** Back to the default name. */
    suspend fun resetCompanionName() {
        store.edit { it.remove(COMPANION_NAME) }
    }

    private companion object {
        val COMPANION_NAME = stringPreferencesKey("companion_name")
    }
}
