package com.kokannadian.companion.voice.android

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.kokannadian.companion.voice.PiperEngineProvider
import com.kokannadian.companion.voice.TtsEngine
import com.kokannadian.companion.voice.piper.DownloadUserAgent
import com.kokannadian.companion.voice.piper.PiperVoiceManager
import com.kokannadian.companion.voice.piper.VoiceDataDownloader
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

    /**
     * The margin kept free on top of a voice download, from the volume's total bytes. The app sets it to chat's
     * `StorageCheck::marginBytes` in `CompanionApplication.onCreate` (:voice doesn't depend on :chat). Read at each
     * download, so a manager built earlier still uses it. Unset, every download is refused as short of space: never
     * a download that could fill the phone.
     */
    @Volatile var marginBytes: ((Long) -> Long)? = null

    private val UNSET_MARGIN: (Long) -> Long = { Long.MAX_VALUE }

    fun manager(context: Context): PiperVoiceManager =
        manager ?: synchronized(this) {
            manager ?: PiperVoiceManager(
                root = File(context.applicationContext.noBackupFilesDir, "piper"),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                downloader = VoiceDataDownloader(userAgent = DownloadUserAgent.of(versionName(context))),
                storage = AndroidVoiceStorage(context),
                marginBytes = { total -> (marginBytes ?: UNSET_MARGIN)(total) },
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

    /** The app's versionName from package info (the app sets it; no device or OS details). */
    private fun versionName(context: Context): String? =
        runCatching {
            val pm = context.packageManager
            val info =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(context.packageName, 0)
                }
            info.versionName
        }.getOrNull()
}
