package com.kokannadian.companion.chat.llm

import java.io.File
import java.util.Locale
import kotlin.math.ceil

/**
 * Free space before the model download (QA follow-up to #126). The download needs what's left to fetch (size minus a
 * resumable `.part`) plus a margin so the phone isn't left nearly full: [MARGIN_PERCENT] of the volume, at least
 * [MARGIN_BYTES] (500 MB) and at most [MARGIN_MAX_BYTES] (2 GB). That stays above Android's own low-storage threshold
 * (min(10%, 500 MB)), so the download never takes the phone down to its "storage space running out" warning,
 * without asking for 10+ GB on a big phone. [marginBytes] is public for other on-device downloads (e.g. Voice).
 * Pure; the app passes StorageManager's allocatable bytes and StatFs's total for the model folder, then asks
 * StorageManager.allocateBytes for [neededBytes] before each download attempt.
 */
object StorageCheck {
    /** Smallest headroom on top of the bytes still to download (500 MB, decimal, like the phone's own storage screen). */
    const val MARGIN_BYTES = 500_000_000L

    /** Largest headroom (2 GB, decimal): 10% of a 128 GB phone would be 12.8 GB, far more than a download needs. */
    const val MARGIN_MAX_BYTES = 2_000_000_000L

    /** Headroom as a share of the model folder's volume, between [MARGIN_BYTES] and [MARGIN_MAX_BYTES]. */
    const val MARGIN_PERCENT = 10

    /**
     * [MARGIN_PERCENT] of [volumeBytes], clamped to [MARGIN_BYTES]..[MARGIN_MAX_BYTES]; an unknown volume (0 or less)
     * gets [MARGIN_BYTES].
     */
    fun marginBytes(volumeBytes: Long): Long =
        (volumeBytes.coerceAtLeast(0L) / 100 * MARGIN_PERCENT).coerceIn(MARGIN_BYTES, MARGIN_MAX_BYTES)

    fun neededBytes(
        spec: ModelSpec,
        partBytes: Long,
        volumeBytes: Long = 0L,
    ): Long = (spec.sizeBytes - partBytes.coerceIn(0L, spec.sizeBytes)) + marginBytes(volumeBytes)

    /** Bytes the user must free first, or 0 when there is room. */
    fun shortBytes(
        spec: ModelSpec,
        partBytes: Long,
        availableBytes: Long,
        volumeBytes: Long = 0L,
    ): Long = (neededBytes(spec, partBytes, volumeBytes) - availableBytes).coerceAtLeast(0L)

    /** The "Free up about X GB" figure: decimal GB, rounded up to one decimal, never below 0.1. */
    fun freeUpGb(shortBytes: Long): Double = (ceil(shortBytes / 100_000_000.0) / 10.0).coerceAtLeast(0.1)

    /** [freeUpGb] for the card's "%1$s": one decimal in the phone's locale ("1.3" in English, "1,3" in French). */
    fun freeUpGbText(
        shortBytes: Long,
        locale: Locale,
    ): String = String.format(locale, "%.1f", freeUpGb(shortBytes))
}

/** What ActivityManager reports (`isLowRamDevice`, `MemoryInfo.totalMem` / `availMem` / `lowMemory`). */
data class DeviceMemory(
    val totalBytes: Long,
    val availBytes: Long,
    val isLowRamDevice: Boolean,
    val lowMemoryNow: Boolean = false,
)

/** Why the chat model won't be offered or loaded. [transient] reasons offer Try again; the others don't. */
enum class CantRunReason(
    val transient: Boolean,
) {
    /** `ActivityManager.isLowRamDevice()` (Android Go class): never offered. */
    LOW_RAM_DEVICE(false),

    /** Less than [RamPolicy.MIN_TOTAL_BYTES] of RAM. */
    TOO_LITTLE_RAM(false),

    /** Enough RAM, but under [RamPolicy.MIN_AVAIL_BYTES] free right now (or the system says memory is low). */
    LOW_MEMORY_NOW(true),

    /** The app died [LoadMarker.MAX_CRASHES] times while loading the model ([LoadMarker]): not loaded again. */
    CRASHED_WHILE_LOADING(false),
}

/**
 * RAM guard for Qwen2.5-1.5B-Instruct Q4_K_M (QA follow-up to #126). Pure, unit-tested. Budget (estimates, not yet
 * measured on a phone): the 1.04 GiB of weights are mmap'd (file-backed pages the kernel can drop and re-read, so
 * `useMmap` stays on); the anonymous part is the KV cache (f16, 28 layers x 2 x 256 KV dims x 2 bytes = 28 KiB per
 * token: 112 MiB at 4096) plus the compute buffer (~300 MiB at batch 256) and the app (~200 MiB).
 *
 * - [MIN_TOTAL_BYTES] 3 GiB: "4 GB" phones report about 3.5-3.8 GiB and pass; "3 GB" phones (about 2.7 GiB) can't
 *   keep 1 GiB of weights resident next to the system and would thrash or be killed.
 * - [MIN_AVAIL_BYTES] 1 GiB free right now: room for the anonymous ~0.6 GiB plus some of the weights in page cache.
 *   Below it the load is likely to get the app killed, so we say so and offer Try again instead.
 * - Context: [CONTEXT_FULL] (4096) when at least [ROOMY_AVAIL_BYTES] (2 GiB) is free, else [CONTEXT_FLOOR] (3072).
 *   The floor is set by the prompt, not RAM: Maya's system prompt measured 1,372 tokens with the pinned tokenizer
 *   (HostPg13Test, 2026-10-30, flirting off), so 2048 would leave under 700 tokens for history and the reply. 3072
 *   saves 28 MiB of KV cache and still leaves about 1,700. There is no history trimming yet, so going lower is owed
 *   that first.
 */
object RamPolicy {
    const val MIN_TOTAL_BYTES = 3L * 1024 * 1024 * 1024
    const val MIN_AVAIL_BYTES = 1L * 1024 * 1024 * 1024
    const val ROOMY_AVAIL_BYTES = 2L * 1024 * 1024 * 1024
    const val CONTEXT_FULL = 4096
    const val CONTEXT_FLOOR = 3072

    /**
     * Phones under this much RAM ("4 GB" and "6 GB" phones report less) get the stricter free-memory floor below: on
     * them the low-memory killer has little else to reclaim, so a load that starts with too little free gets the app killed.
     */
    const val SMALL_PHONE_TOTAL_BYTES = 6L * 1024 * 1024 * 1024

    /** On a small phone, free RAM must be at least this much, or [modelFloorBytes] if that is more. */
    const val SMALL_PHONE_MIN_AVAIL_BYTES = 2L * 1024 * 1024 * 1024

    /** Added to [MODEL_RESIDENT_SHARE] of the model file for [modelFloorBytes]: KV cache, compute buffer and the app. */
    const val MODEL_OVERHEAD_BYTES = 512L * 1024 * 1024

    /** The part of the mmap'd weights that has to stay resident while it generates. */
    const val MODEL_RESIDENT_SHARE = 0.6

    /** Free RAM a small phone needs for a model file of [modelBytes]: 0.6 of the weights plus 0.5 GiB. */
    fun modelFloorBytes(modelBytes: Long): Long = (modelBytes.coerceAtLeast(0L) * MODEL_RESIDENT_SHARE).toLong() + MODEL_OVERHEAD_BYTES

    sealed interface Verdict {
        data class CanRun(
            val contextLength: Int,
        ) : Verdict

        data class CantRun(
            val reason: CantRunReason,
        ) : Verdict
    }

    /**
     * null [memory] = unknown (tests, host): no guard, full context. [modelBytes] is the model file's size, for the
     * small-phone floor (under [SMALL_PHONE_TOTAL_BYTES] of RAM, free RAM must be at least the larger of
     * [SMALL_PHONE_MIN_AVAIL_BYTES] and [modelFloorBytes], else [CantRunReason.LOW_MEMORY_NOW] with its Try again).
     */
    fun assess(
        memory: DeviceMemory?,
        modelBytes: Long = 0L,
    ): Verdict {
        if (memory == null) return Verdict.CanRun(CONTEXT_FULL)
        val smallPhone = memory.totalBytes in 1 until SMALL_PHONE_TOTAL_BYTES
        val smallPhoneFloor = maxOf(SMALL_PHONE_MIN_AVAIL_BYTES, modelFloorBytes(modelBytes))
        return when {
            memory.isLowRamDevice -> Verdict.CantRun(CantRunReason.LOW_RAM_DEVICE)
            memory.totalBytes in 1 until MIN_TOTAL_BYTES -> Verdict.CantRun(CantRunReason.TOO_LITTLE_RAM)
            memory.lowMemoryNow || memory.availBytes < MIN_AVAIL_BYTES -> Verdict.CantRun(CantRunReason.LOW_MEMORY_NOW)
            smallPhone && memory.availBytes < smallPhoneFloor -> Verdict.CantRun(CantRunReason.LOW_MEMORY_NOW)
            memory.availBytes >= ROOMY_AVAIL_BYTES -> Verdict.CanRun(CONTEXT_FULL)
            else -> Verdict.CanRun(CONTEXT_FLOOR)
        }
    }
}

/**
 * Crash-safe loading marker. [begin] writes the attempt count before the native load; once the load returns, a normal
 * failure writes 0 and a success [restore]s the count from before it. ModelSetup also sets it again while the first reply
 * after a load is generating (from its start to its completion), so a kill during that reply counts too, but a kill while
 * the loaded model sits idle doesn't. If the process is killed mid-load or mid-first-reply (low-memory killer, native
 * crash) the count survives, so the next start doesn't load again on its own: after one such death it waits for the user's Try again,
 * after [MAX_CRASHES] it is [CantRunReason.CRASHED_WHILE_LOADING] and the app stops trying (no crash loop).
 *
 * The count is cleared by a first reply that completes (a Try again that works after one death), by Clear storage (the file is
 * in app storage), and by an app update: the file records the [appVersionCode] that wrote it ("count@versionCode"),
 * and a count written by another version (or by a build before the version was recorded) reads as 0, so an update
 * that may fix the crash gets one more automatic try. The file is overwritten, never deleted; reading it never throws.
 */
class LoadMarker(
    dir: File,
    /** The app's versionCode (BuildConfig.VERSION_CODE); 0 = unknown, which only matches a file written with 0. */
    private val appVersionCode: Long = 0L,
) {
    private val file = File(dir, FILE_NAME)

    /** Loads that started and never finished under this app version. */
    val unfinished: Int
        get() =
            runCatching {
                val text = file.readText().trim()
                val count = text.substringBefore('@').toInt()
                val version = if ('@' in text) text.substringAfter('@').toLong() else null
                if (version == appVersionCode) count.coerceAtLeast(0) else 0
            }.getOrDefault(0)

    fun begin() = write(unfinished + 1)

    fun finished() = write(0)

    /** Puts back [count] (what [unfinished] read before [begin]): the attempt returned, earlier deaths still count. */
    fun restore(count: Int) = write(count.coerceAtLeast(0))

    private fun write(n: Int) {
        runCatching {
            file.parentFile?.mkdirs()
            java.io.FileOutputStream(file).use {
                it.write("$n@$appVersionCode".toByteArray())
                it.fd.sync() // on disk before the native load starts, so a kill right after still counts
            }
        }
    }

    companion object {
        const val FILE_NAME = "model-loading.marker"
        const val MAX_CRASHES = 2
    }
}
