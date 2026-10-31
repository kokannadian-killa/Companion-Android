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

    suspend fun setEngine(engine: TtsEngineChoice) = edit { it[ENGINE] = engine.name }

    /**
     * null = no Piper voice chosen. Doesn't change "Match my companion": its current value is written first, so a
     * store that only had the derived default keeps reading the same value afterwards.
     */
    suspend fun setPiperVoice(id: String?) =
        edit {
            it[PIPER_FOLLOWS_COMPANION] = followsCompanion(it)
            if (id == null) it.remove(PIPER_VOICE) else it[PIPER_VOICE] = id
        }

    /** The user picked [id] themselves: it overrides every companion's own voice ("Match my companion" off). */
    suspend fun pickPiperVoice(id: String) =
        edit {
            it[PIPER_VOICE] = id
            it[PIPER_FOLLOWS_COMPANION] = false
        }

    /** "Match my companion" on or off (see [VoiceSettings.piperFollowsCompanion]). Keeps the picked voice. */
    suspend fun setPiperFollowsCompanion(follow: Boolean) = edit { it[PIPER_FOLLOWS_COMPANION] = follow }

    /** Privacy opt-in for the system (possibly cloud) recognizer. Not touched by [resetVoice]. */
    suspend fun setAllowOnlineRecognition(allowed: Boolean) = edit { it[ALLOW_ONLINE_RECOGNITION] = allowed }

    suspend fun markMicPermissionRequested() = edit { it[MIC_REQUESTED] = true }

    /** Back to the default sound (keeps the mic-requested flag and the online-recognition choice). */
    suspend fun resetVoice() =
        edit {
            it.remove(SPEAK_REPLIES)
            it.remove(VOICE_NAME)
            it.remove(SPEECH_RATE)
            it.remove(PITCH)
            it.remove(ENGINE)
            it.remove(PIPER_VOICE)
            it.remove(PIPER_FOLLOWS_COMPANION)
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
            allowOnlineRecognition = p[ALLOW_ONLINE_RECOGNITION] ?: false,
            engine = TtsEngineChoice.entries.firstOrNull { it.name == p[ENGINE] } ?: TtsEngineChoice.SYSTEM,
            piperVoiceId = p[PIPER_VOICE],
            piperFollowsCompanion = followsCompanion(p),
        )
    }

    /**
     * Stored value, else derived: a Piper voice saved before roster voices existed was the user's pick, so it keeps
     * overriding (off); with no saved voice, companions use their own voices (on).
     */
    private fun followsCompanion(p: Preferences): Boolean = p[PIPER_FOLLOWS_COMPANION] ?: (p[PIPER_VOICE] == null)

    private companion object {
        val SPEAK_REPLIES = booleanPreferencesKey("speak_replies")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val PITCH = floatPreferencesKey("pitch")
        val MIC_REQUESTED = booleanPreferencesKey("mic_permission_requested")
        val ALLOW_ONLINE_RECOGNITION = booleanPreferencesKey("allow_online_recognition")
        val ENGINE = stringPreferencesKey("tts_engine")
        val PIPER_VOICE = stringPreferencesKey("piper_voice_id")
        val PIPER_FOLLOWS_COMPANION = booleanPreferencesKey("piper_follows_companion")
    }
}
