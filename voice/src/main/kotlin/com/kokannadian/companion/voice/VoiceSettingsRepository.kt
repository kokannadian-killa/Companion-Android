package com.kokannadian.companion.voice

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Persists [VoiceSettings] in a Preferences DataStore. Values are clamped on read and write,
 * so a bad stored value can never reach the TTS engine.
 * On Android, get the store from `Context.voiceSettingsDataStore` (see VoiceSettingsDataStore.kt).
 */
class VoiceSettingsRepository(
    private val store: DataStore<Preferences>,
) {
    val settings: Flow<VoiceSettings> =
        store.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .map(::read)
            .distinctUntilChanged()

    suspend fun setSpeakReplies(enabled: Boolean) = edit { it[SPEAK_REPLIES] = enabled }

    /** null = engine default. */
    suspend fun setVoice(name: String?) =
        edit {
            if (name == null) it.remove(VOICE_NAME) else it[VOICE_NAME] = name
        }

    suspend fun setSpeechRate(rate: Float) = edit { it[SPEECH_RATE] = VoiceSettings.clampRate(rate) }

    suspend fun setPitch(pitch: Float) = edit { it[PITCH] = VoiceSettings.clampPitch(pitch) }

    suspend fun markMicPermissionRequested() = edit { it[MIC_REQUESTED] = true }

    /** Back to defaults (keeps the mic-requested flag, which reflects system state). */
    suspend fun resetVoice() =
        edit {
            it.remove(SPEAK_REPLIES)
            it.remove(VOICE_NAME)
            it.remove(SPEECH_RATE)
            it.remove(PITCH)
        }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit(block)
    }

    private fun read(p: Preferences): VoiceSettings {
        val defaults = VoiceSettings()
        return VoiceSettings(
            speakReplies = p[SPEAK_REPLIES] ?: defaults.speakReplies,
            voiceName = p[VOICE_NAME]?.takeIf(String::isNotBlank),
            speechRate = VoiceSettings.clampRate(p[SPEECH_RATE] ?: defaults.speechRate),
            pitch = VoiceSettings.clampPitch(p[PITCH] ?: defaults.pitch),
            micPermissionRequested = p[MIC_REQUESTED] ?: false,
        )
    }

    private companion object {
        val SPEAK_REPLIES = booleanPreferencesKey("speak_replies")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val PITCH = floatPreferencesKey("pitch")
        val MIC_REQUESTED = booleanPreferencesKey("mic_permission_requested")
    }
}
