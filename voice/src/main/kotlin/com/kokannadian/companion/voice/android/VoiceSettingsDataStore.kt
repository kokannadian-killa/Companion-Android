package com.kokannadian.companion.voice.android

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * The app-wide voice settings store (file `voice_settings.preferences_pb`). Use one instance per process. An unreadable
 * file is replaced by an empty one ([voiceSettingsCorruptionHandler]), so the voice settings read as their defaults
 * instead of failing at every launch.
 */
val Context.voiceSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voice_settings",
    corruptionHandler = voiceSettingsCorruptionHandler(),
)

/**
 * For [voiceSettingsDataStore]: a [CorruptionException] replaces the file with empty preferences (every voice setting
 * at its default, the same as a fresh install). Nothing is logged (STORE.md §6.3 R14: the app logs nothing);
 * [onCorruption] is for tests and never sees the file's contents.
 */
fun voiceSettingsCorruptionHandler(onCorruption: (CorruptionException) -> Unit = {}): ReplaceFileCorruptionHandler<Preferences> =
    ReplaceFileCorruptionHandler { e ->
        onCorruption(e)
        emptyPreferences()
    }

/** Repository over [voiceSettingsDataStore]. */
fun Context.voiceSettingsRepository(): com.kokannadian.companion.voice.VoiceSettingsRepository =
    com.kokannadian.companion.voice
        .VoiceSettingsRepository(applicationContext.voiceSettingsDataStore)
