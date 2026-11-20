package com.kokannadian.companion.voice.piper

import java.io.File
import java.io.IOException

/**
 * The volume a voice download writes to. On Android [allocatableBytes] / [allocateBytes] are StorageManager's
 * getAllocatableBytes / allocateBytes for the folder's volume (they count, and clear, cache the system may remove);
 * [usableBytes] / [totalBytes] are the plain file-system figures used when StorageManager can't be asked.
 * Any of them may throw; [VoiceStorageGuard.check] never does.
 */
interface VoiceStorage {
    @Throws(IOException::class)
    fun allocatableBytes(dir: File): Long

    @Throws(IOException::class)
    fun allocateBytes(
        dir: File,
        bytes: Long,
    )

    fun usableBytes(dir: File): Long = existing(dir).usableSpace

    fun totalBytes(dir: File): Long = existing(dir).totalSpace

    companion object {
        /** No guard (JVM tests and callers that don't pass a [VoiceStorage]): always enough space, nothing allocated. */
        val UNLIMITED: VoiceStorage =
            object : VoiceStorage {
                override fun allocatableBytes(dir: File) = Long.MAX_VALUE

                override fun allocateBytes(
                    dir: File,
                    bytes: Long,
                ) = Unit

                override fun usableBytes(dir: File) = Long.MAX_VALUE

                override fun totalBytes(dir: File) = 0L
            }

        /** [dir], or its nearest folder that exists (a voice folder isn't created until the first file is written). */
        fun existing(dir: File): File {
            var d: File? = dir.absoluteFile
            while (d != null && !d.exists()) d = d.parentFile
            return d ?: dir
        }
    }
}

/**
 * Free-space guard before a Piper voice download, so a download never fills the phone (which brings up Android's
 * "free up space" prompt). Needed = the voice download size + a margin. The margin rule isn't here: the caller passes
 * it as a function of the volume's total bytes (the app passes chat's `StorageCheck.marginBytes`, the same rule as the
 * model download; :voice doesn't depend on :chat). Pure apart from [VoiceStorage]; call it off the main thread.
 */
object VoiceStorageGuard {
    /** No margin: only for [VoiceStorage.UNLIMITED] (JVM tests); the app always passes its margin rule. */
    val NO_MARGIN: (Long) -> Long = { 0L }

    sealed interface Result {
        data object Enough : Result

        data class Short(
            val shortBytes: Long,
        ) : Result
    }

    /** [downloadBytes] + [marginBytes], never overflowing; negative figures count as 0. */
    fun neededBytes(
        downloadBytes: Long,
        marginBytes: Long,
    ): Long {
        val margin = marginBytes.coerceAtLeast(0L)
        return downloadBytes.coerceAtLeast(0L).coerceAtMost(Long.MAX_VALUE - margin) + margin
    }

    /**
     * [Result.Short] when [dir]'s volume can't take [downloadBytes] plus [marginBytes] of its total (0 when the total
     * can't be read). With [allocate], an [Result.Enough] from StorageManager also asks it to free cache for that many
     * bytes (allocateBytes). If StorageManager throws (an IOException, a SecurityException, anything), falls back to
     * [VoiceStorage.usableBytes] with the same margin; if that fails too, or the margin can't be worked out, it refuses
     * the download rather than risking a full disk.
     * Never throws.
     */
    fun check(
        storage: VoiceStorage,
        dir: File,
        downloadBytes: Long,
        marginBytes: (Long) -> Long,
        allocate: Boolean = true,
    ): Result {
        val total =
            try {
                storage.totalBytes(dir)
            } catch (e: Exception) {
                0L // unknown volume: the margin rule's minimum applies
            }
        val needed =
            try {
                neededBytes(downloadBytes, marginBytes(total))
            } catch (e: Exception) {
                return Result.Short(downloadBytes.coerceAtLeast(1L)) // no margin figure: don't risk filling the phone
            }
        try {
            val have = storage.allocatableBytes(dir)
            if (have < needed) return Result.Short(needed - have)
            if (allocate) storage.allocateBytes(dir, needed)
            return Result.Enough
        } catch (e: Exception) {
            // StorageManager couldn't be asked (or couldn't free that much): plain free space below.
        }
        return try {
            val usable = storage.usableBytes(dir)
            if (usable < needed) Result.Short(needed - usable) else Result.Enough
        } catch (e: Exception) {
            Result.Short(needed) // can't tell at all: don't risk filling the phone
        }
    }

    /** Shown after the card's existing "Download failed: " prefix. */
    const val SHORT_MESSAGE = "Not enough free space"
}
