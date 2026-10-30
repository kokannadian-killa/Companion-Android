package com.kokannadian.companion.voice.android

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/** The app-wide voice settings store (file `voice_settings.preferences_pb`). Use one instance per process. */
val Context.voiceSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "voice_settings")

/** Repository over [voiceSettingsDataStore]. */
fun Context.voiceSettingsRepository(): com.kokannadian.companion.voice.VoiceSettingsRepository =
    com.kokannadian.companion.voice
        .VoiceSettingsRepository(applicationContext.voiceSettingsDataStore)
