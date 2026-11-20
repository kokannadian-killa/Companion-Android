package com.kokannadian.companion.app.chat

import android.content.Context
import android.os.StatFs
import android.os.storage.StorageManager
import java.io.File
import java.io.IOException

/**
 * The Android side of the model download's free-space guard ([com.kokannadian.companion.chat.llm.StorageCheck]), one
 * place for the three numbers [com.kokannadian.companion.chat.llm.ModelSetup] asks for:
 * - [allocatableBytes]: what the app may use in the model folder, counting other apps' cache the system can clear.
 * - [volumeBytes]: the folder's volume size, for the margin (10% of the volume, 500 MB to 2 GB).
 * - [reserve]: StorageManager.allocateBytes, which really clears that cache before a download attempt. Counting clearable
 *   cache without asking for it let a 1.1 GB download fill the phone, so Android showed its "storage space running out"
 *   prompt. A refusal ([IOException]) or any other error reports the bytes still short, so the existing free-space card
 *   shows instead of a download.
 * Never throws. Called off the main thread (ModelSetup runs on Dispatchers.IO).
 */
internal object ModelStorage {
    fun allocatableBytes(
        context: Context,
        dir: File,
    ): Long =
        runCatching {
            val storage = context.getSystemService(StorageManager::class.java)
            storage.getAllocatableBytes(storage.getUuidForPath(dir))
        }.getOrElse { availableBytes(dir) }

    /** Total bytes of [dir]'s volume; 0 when unknown (the margin is then its 500 MB minimum). */
    fun volumeBytes(dir: File): Long = runCatching { StatFs(dir.path).totalBytes }.getOrDefault(0L)

    /** Bytes still short after asking StorageManager for [needed] bytes in [dir]; 0 when they are free now. */
    fun reserve(
        context: Context,
        dir: File,
        needed: Long,
    ): Long {
        val storage = runCatching { context.getSystemService(StorageManager::class.java) }.getOrNull() ?: return 0L
        return reserve(needed, allocate = { storage.allocateBytes(storage.getUuidForPath(dir), it) }, available = { availableBytes(dir) })
    }

    /** [reserve] with the platform calls passed in (tests). A failed [allocate] reports [needed] minus [available], at least 1. */
    fun reserve(
        needed: Long,
        allocate: (Long) -> Unit,
        available: () -> Long,
    ): Long =
        try {
            allocate(needed)
            0L
        } catch (_: IOException) {
            short(needed, available)
        } catch (_: RuntimeException) {
            short(needed, available)
        }

    private fun short(
        needed: Long,
        available: () -> Long,
    ): Long = (needed - runCatching(available).getOrDefault(0L)).coerceAtLeast(1L)

    private fun availableBytes(dir: File): Long = runCatching { StatFs(dir.path).availableBytes }.getOrDefault(0L)
}
