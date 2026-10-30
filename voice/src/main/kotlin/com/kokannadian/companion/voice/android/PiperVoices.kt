package com.kokannadian.companion.voice.android

import android.content.Context
import com.kokannadian.companion.voice.PiperEngineProvider
import com.kokannadian.companion.voice.TtsEngine
import com.kokannadian.companion.voice.piper.PiperVoiceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * Process-wide access to downloaded Piper voices. Voice data lives in `noBackupFilesDir/piper` (excluded from
 * backups). Downloads use the app's INTERNET permission, which comes from :chat; :voice's own manifest has none.
 */
object PiperVoices {
    @Volatile private var manager: PiperVoiceManager? = null

    fun manager(context: Context): PiperVoiceManager =
        manager ?: synchronized(this) {
            manager ?: PiperVoiceManager(
                root = File(context.applicationContext.noBackupFilesDir, "piper"),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            ).also { manager = it }
        }

    /** Loads (lazily, on the Piper worker thread) the chosen voice; one engine at a time. */
    fun engineProvider(manager: PiperVoiceManager): PiperEngineProvider =
        object : PiperEngineProvider {
            private var current: Pair<String, TtsEngine>? = null

            @Synchronized
            override fun engineFor(voiceId: String): TtsEngine? {
                if (!PiperTtsEngine.isSupportedDevice()) return null
                val files = manager.installedFiles(voiceId)
                current?.let { (id, engine) ->
                    if (id == voiceId && files != null) return engine
                    engine.shutdown()
                    current = null
                }
                files ?: return null
                return PiperTtsEngine(files).also { current = voiceId to it }
            }
        }
}
