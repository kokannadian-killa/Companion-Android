package com.kokannadian.companion.voice.android

import android.content.Context
import android.os.storage.StorageManager
import com.kokannadian.companion.voice.piper.VoiceStorage
import java.io.File
import java.io.IOException

/** [VoiceStorage] on StorageManager (minSdk 26: getAllocatableBytes / allocateBytes always exist). Throws; the guard catches. */
class AndroidVoiceStorage(
    context: Context,
) : VoiceStorage {
    private val app = context.applicationContext

    private fun storage(): StorageManager = app.getSystemService(StorageManager::class.java) ?: throw IOException("No StorageManager")

    override fun allocatableBytes(dir: File): Long {
        val sm = storage()
        return sm.getAllocatableBytes(sm.getUuidForPath(VoiceStorage.existing(dir)))
    }

    override fun allocateBytes(
        dir: File,
        bytes: Long,
    ) {
        val sm = storage()
        sm.allocateBytes(sm.getUuidForPath(VoiceStorage.existing(dir)), bytes)
    }
}
