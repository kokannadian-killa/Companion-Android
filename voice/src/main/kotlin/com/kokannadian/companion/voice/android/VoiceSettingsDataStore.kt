package com.kokannadian.companion.voice.android

import android.content.Context
import android.util.Log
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
 * at its default, the same as a fresh install). [log] gets the exception's class only, never the file's contents.
 */
fun voiceSettingsCorruptionHandler(
    log: (String) -> Unit = { Log.w(VOICE_SETTINGS_LOG_TAG, it) },
): ReplaceFileCorruptionHandler<Preferences> =
    ReplaceFileCorruptionHandler { e: CorruptionException ->
        log("voice_settings unreadable (${e.javaClass.simpleName}); reset to defaults")
        emptyPreferences()
    }

private const val VOICE_SETTINGS_LOG_TAG = "CompanionVoice"

/** Repository over [voiceSettingsDataStore]. */
fun Context.voiceSettingsRepository(): com.kokannadian.companion.voice.VoiceSettingsRepository =
    com.kokannadian.companion.voice
        .VoiceSettingsRepository(applicationContext.voiceSettingsDataStore)
