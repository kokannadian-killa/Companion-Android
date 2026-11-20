package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Where the on-device model is: drives the chat's download prompt and progress card. */
sealed interface ModelState {
    /** Not known yet: [ModelSetup.start] hasn't checked the native bridge or the file (the app's initial state). */
    data object Checking : ModelState

    /**
     * No usable native llama.cpp bridge: the build has none (BuildConfig.CHAT_NATIVE false: Echo only, no prompt), or
     * it has one that can't load on this phone (the app shows "can't run here", never Echo).
     */
    data object Unavailable : ModelState

    /** Not on the phone yet: the user is asked first (size + Wi-Fi), nothing downloads on its own. */
    data object NeedsDownload : ModelState

    data class Downloading(
        val bytes: Long,
        val total: Long,
        val attempt: Int,
    ) : ModelState

    data object Loading : ModelState

    data object Ready : ModelState

    data class Failed(
        val reason: Reason,
        val detail: String,
        /** [Reason.STORAGE] only: bytes to free before the download can start ([StorageCheck]). */
        val shortBytes: Long = 0L,
    ) : ModelState

    /**
     * [Reason.STORAGE]: not enough free space, found before (or during) the download; never retried on its own.
     * [Reason.LOAD] also covers a previous load that never finished ([LoadMarker]): Try again loads it once more.
     */
    enum class Reason { DOWNLOAD, CHECKSUM, LOAD, STORAGE }

    /**
     * The phone can't run the model ([RamPolicy], [LoadMarker]); shown before any download prompt. Try again only when
     * [CantRunReason.transient] (low free memory right now).
     */
    data class CantRun(
        val reason: CantRunReason,
    ) : ModelState
}

/** What the download prompt must show before anything is fetched. [approve] only from the user's "Download" tap. */
class ModelDownloadPrompt internal constructor(
    val spec: ModelSpec,
    /** True when the active network is metered (mobile data): the prompt recommends Wi-Fi. */
    val metered: Boolean,
) {
    fun approve(): ApprovedModelDownload = ApprovedModelDownload(this)
}

/** Proof that the user approved the download. Single use. */
class ApprovedModelDownload internal constructor(
    val prompt: ModelDownloadPrompt,
) {
    internal val used = AtomicBoolean(false)
}

/**
 * First-run setup of the on-device model: find it, or (only after the user approves a [ModelDownloadPrompt]) download it
 * with [ModelDownloader] (resume + retry, SHA-256 checked, refused on mismatch), then load it into [engine].
 * [onReady] / [onUnavailable] tell the app to switch the chat to the model or back to its fallback. Only builds without
 * the native bridge have one (Echo); in a native build a failure leaves the chat unable to reply until the model loads
 * ([SwitchableLlmBackend] `fallbackAllowed = false` throws [ModelNotReadyException]; app/.../chat/ChatSession.kt:141-144).
 * The file lives in [dir] (app-private, no-backup); it is never bundled in the APK.
 */
class ModelSetup(
    private val dir: File,
    private val engine: LlmEngine,
    private val engineAvailable: () -> Boolean,
    private val downloader: ModelDownloader,
    private val onReady: (LlmEngine, ModelSpec) -> Unit,
    private val onUnavailable: () -> Unit,
    val spec: ModelSpec = ModelCatalog.DEFAULT,
    private val config: (File) -> ModelConfig = { ModelConfig(it.path) },
    private val attempts: Int = 3,
    private val backoffMs: (Int) -> Long = { 2_000L * it * it },
    /** The app passes [ModelState.Checking] (nothing is known before [start]); tests keep the old NeedsDownload default. */
    initialState: ModelState = ModelState.NeedsDownload,
    /** Bytes the app can use in [dir] (the app asks StorageManager, which counts clearable cache); default = no guard. */
    private val freeBytes: (File) -> Long = { Long.MAX_VALUE },
    /** Total size of [dir]'s volume, for [StorageCheck.marginBytes]; 0 = unknown (the 500 MB minimum margin). */
    private val volumeBytes: (File) -> Long = { 0L },
    /**
     * Makes the bytes free in [dir] before an attempt (the app calls StorageManager.allocateBytes, which clears other
     * apps' cache as needed): 0 when they are, else how many bytes are still short. Called on Dispatchers.IO. Default =
     * nothing to reserve.
     */
    private val reserveBytes: (dir: File, needed: Long) -> Long = { _, _ -> 0L },
    /** ActivityManager's view of RAM; null = unknown (no guard). Read on every start / download / load. */
    private val memory: () -> DeviceMemory? = { null },
    /** BuildConfig.VERSION_CODE: an app update clears the loading marker's crash count ([LoadMarker]). */
    appVersionCode: Long = 0L,
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<ModelState> = _state.asStateFlow()
    private val lock = Mutex()

    val file: File get() = File(dir, spec.fileName)

    private val marker = LoadMarker(dir, appVersionCode)

    /** The fetch part of [download] (attempts, backoff and resume), while it runs: what [cancelDownload] stops. */
    @Volatile private var fetchJob: Job? = null

    /**
     * True only after [onReady] succeeded, until the next load, failure or [unload]. [start] and [retryLoad] trust this,
     * not [LlmEngine.isLoaded]: an [LlmEngine.unload] that threw can leave the engine loaded while the chat is on Echo.
     */
    @Volatile private var handedToChat = false

    /**
     * The first reply after load `id`: `id` while it hasn't started, `-id` while it is generating ([marker] is set then, so
     * a kill during it counts like a kill during the load), 0 once it is over or there is none. Each load gets a new id,
     * so a reply on an older load can't take or clear a newer load's turn.
     */
    private val awaitingFirstReply = AtomicLong(0L)
    private val loads = AtomicLong(0L)

    /** Set by [cancelDownload] for the download in progress; reset when the next [download] starts. */
    private val cancelRequested = AtomicBoolean(false)

    /** Present and complete. The hash was checked before the file was moved into place, so it isn't re-hashed here. */
    val isInstalled: Boolean get() = file.isFile && file.length() == spec.sizeBytes

    /**
     * On app start: load the model if it is already here, else wait for the user (no automatic download). The RAM guard
     * and the loading marker come first, so a phone that can't run it is told so before any download prompt, and a load
     * that killed the app last time isn't repeated on its own.
     */
    suspend fun start() =
        lock.withLock {
            when {
                !engineAvailable() -> _state.value = ModelState.Unavailable
                handedToChat && engine.isLoaded -> _state.value = ModelState.Ready
                cantRun() -> Unit
                isInstalled && marker.unfinished > 0 ->
                    _state.value =
                        ModelState.Failed(ModelState.Reason.LOAD, "the last load didn't finish (the app was closed or ran out of memory)")
                isInstalled -> loadLocked()
                else -> _state.value = ModelState.NeedsDownload
            }
        }

    /** The user's "Try again" (after a load failure, an unfinished load, or low memory): loads if the guards allow. */
    suspend fun retryLoad() =
        lock.withLock {
            when {
                !engineAvailable() -> _state.value = ModelState.Unavailable
                handedToChat && engine.isLoaded -> _state.value = ModelState.Ready
                cantRun() -> Unit
                isInstalled -> loadLocked()
                else -> _state.value = ModelState.NeedsDownload
            }
        }

    /** Sets [ModelState.CantRun] and returns true when [RamPolicy] or [LoadMarker] says no. */
    private fun cantRun(): Boolean {
        val reason =
            if (marker.unfinished >= LoadMarker.MAX_CRASHES) {
                CantRunReason.CRASHED_WHILE_LOADING
            } else {
                (RamPolicy.assess(memory(), spec.sizeBytes) as? RamPolicy.Verdict.CantRun)?.reason
            }
        if (reason != null) _state.value = ModelState.CantRun(reason)
        return reason != null
    }

    /** Bytes to free first for the rest of the download, or 0. */
    private fun storageShort(): Long =
        StorageCheck.shortBytes(spec, partBytes(), runCatching { freeBytes(dir) }.getOrDefault(Long.MAX_VALUE), volume())

    private fun volume(): Long = runCatching { volumeBytes(dir) }.getOrDefault(0L)

    /**
     * After [storageShort] passed: asks the system to actually make that room ([reserveBytes]), so the download can't fill the
     * phone with space that was only "clearable" on paper. Bytes still short, or 0. A throw counts as short, by what
     * [storageShort] says or at least 1 byte, so the free-space card shows instead of a download that would fill the disk.
     */
    private suspend fun reserveShort(): Long =
        withContext(Dispatchers.IO) {
            runCatching { reserveBytes(dir, StorageCheck.neededBytes(spec, partBytes(), volume())) }
                .getOrElse { storageShort().coerceAtLeast(1L) }
                .coerceAtLeast(0L)
        }

    /**
     * The prompt to show, or null if there is nothing to ask (no native engine, already here, or busy). Reads only [state]
     * and the file, never [engineAvailable]: the UI calls this on the main thread and must not trigger the native
     * library load. [state] is NeedsDownload / Failed only once [start] or [download] (off Main) found the engine.
     */
    fun prompt(metered: Boolean): ModelDownloadPrompt? =
        when (_state.value) {
            // STORAGE too: after freeing space the user taps Download again (the space is checked again then).
            ModelState.NeedsDownload, is ModelState.Failed -> if (!isInstalled) ModelDownloadPrompt(spec, metered) else null
            else -> null
        }

    /**
     * Downloads (after approval) and loads. Network errors retry with backoff and resume; a bad hash stops at once.
     * [cancelDownload] stops the fetch: the partial file is deleted and the state goes back to [ModelState.NeedsDownload].
     */
    suspend fun download(approved: ApprovedModelDownload) {
        require(approved.prompt.spec == spec) { "approval is for another model" }
        check(approved.used.compareAndSet(false, true)) { "approval already used" }
        lock.withLock {
            if (!engineAvailable()) {
                _state.value = ModelState.Unavailable
                return
            }
            if (cantRun()) return
            if (!isInstalled) {
                dir.mkdirs()
                cancelRequested.set(false)
                // A child job, so the user's Cancel stops only the fetch (and its backoff), not the caller's coroutine.
                val fetched: Boolean? =
                    coroutineScope {
                        // LAZY: assign [fetchJob] before any progress, so a Cancel that races the first bytes still
                        // finds the job (otherwise cancelDownload returns false and the caller's join waits out the
                        // slow stream until withTimeout).
                        val job = async(start = CoroutineStart.LAZY) { fetchLocked() }
                        fetchJob = job
                        job.start()
                        try {
                            job.join() // waits until the downloader has closed the .part, also after a cancel
                        } finally {
                            fetchJob = null
                        }
                        if (job.isCancelled) null else job.await()
                    }
                if (cancelRequested.get() && !isInstalled) {
                    // Cancelled: only this download's own partial file goes; a finished model or anything else stays.
                    partFile().delete()
                    _state.value = ModelState.NeedsDownload
                    return
                }
                if (fetched != true) return
            }
            loadLocked()
        }
    }

    /**
     * The user's Cancel on the download card. Stops the download in progress (or its wait before the next attempt); once it
     * has stopped, [download] deletes the partial `<fileName>.part` (nothing else) and the card shows Download again.
     * The state goes back to [ModelState.NeedsDownload] at once, so the card never shows progress after the tap.
     * Returns false when nothing is downloading (already finished, failed or not started). Safe on the main thread.
     */
    fun cancelDownload(): Boolean {
        val job = fetchJob ?: return false
        if (!job.isActive || !cancelRequested.compareAndSet(false, true)) return false
        _state.value = ModelState.NeedsDownload
        job.cancel()
        return true
    }

    /** The attempts loop: true once the file is in place, false after a failure (the state says which). */
    private suspend fun fetchLocked(): Boolean {
        var attempt = 1
        while (true) {
            // Checked before every attempt and after every failure: a full disk is never retried on its own.
            val short = storageShort().takeIf { it > 0 } ?: reserveShort()
            if (short > 0) {
                _state.value = ModelState.Failed(ModelState.Reason.STORAGE, "need $short more bytes free", short)
                return false
            }
            try {
                progress(ModelState.Downloading(partBytes(), spec.sizeBytes, attempt))
                downloader.download(spec, dir) { have, total -> progress(ModelState.Downloading(have, total, attempt)) }
                return true
            } catch (e: CancellationException) {
                throw e
            } catch (e: ModelChecksumException) {
                _state.value = ModelState.Failed(ModelState.Reason.CHECKSUM, e.message.orEmpty())
                return false
            } catch (e: Exception) {
                val short = storageShort()
                if (short > 0) {
                    _state.value = ModelState.Failed(ModelState.Reason.STORAGE, "need $short more bytes free", short)
                    return false
                }
                if (attempt >= attempts) {
                    _state.value = ModelState.Failed(ModelState.Reason.DOWNLOAD, e.message ?: e.javaClass.simpleName)
                    return false
                }
                delay(backoffMs(attempt))
                attempt++
            }
        }
    }

    /** Progress, unless the user has cancelled (the card already shows Download again). */
    private fun progress(s: ModelState.Downloading) {
        if (!cancelRequested.get()) _state.value = s
    }

    /** Releases the model; the chat goes back to Echo. */
    suspend fun unload() =
        lock.withLock {
            handedToChat = false
            onUnavailable()
            endAttempt()
            engine.unload()
            _state.value = if (engineAvailable()) ModelState.NeedsDownload else ModelState.Unavailable
        }

    /**
     * The app's `ComponentCallbacks2.onTrimMemory`: at [TRIM_MEMORY_RUNNING_CRITICAL] and [TRIM_MEMORY_COMPLETE] the
     * model is released (the engine cancels a reply in progress and frees the handle once it has stopped), the chat is
     * told it is unavailable, and the card shows low memory with Try again ([CantRunReason.LOW_MEMORY_NOW]). Other levels
     * do nothing. Returns true when it released a model the chat had.
     */
    suspend fun onTrimMemory(level: Int): Boolean {
        if (!unloadsOnTrim(level)) return false
        return lock.withLock {
            if (!handedToChat) return@withLock false
            handedToChat = false
            onUnavailable()
            endAttempt()
            try {
                engine.unload()
            } finally {
                _state.value = ModelState.CantRun(CantRunReason.LOW_MEMORY_NOW)
            }
            true
        }
    }

    /** No first reply to watch any more; one generating now is stopped on purpose, so its marker is cleared (not a crash). */
    private fun endAttempt() {
        if (awaitingFirstReply.getAndSet(0L) < 0L) marker.finished()
    }

    /**
     * What [onReady] hands to the chat: [engine] itself, except that the first generation after load [id] sets [marker] as
     * it starts and clears it when it ends in any way the process survives (done, an error, or cancelled). Later ones
     * don't touch it.
     */
    private inner class FirstReplyWatch(
        private val inner: LlmEngine,
        private val id: Long,
    ) : LlmEngine by inner {
        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> =
            inner
                .generate(prompt, params)
                .onStart { if (awaitingFirstReply.compareAndSet(id, -id)) marker.begin() }
                .onCompletion { if (awaitingFirstReply.compareAndSet(-id, 0L)) marker.finished() }
    }

    private suspend fun loadLocked() {
        val ram = RamPolicy.assess(memory(), spec.sizeBytes)
        if (ram is RamPolicy.Verdict.CantRun) {
            _state.value = ModelState.CantRun(ram.reason)
            return
        }
        val ctx = (ram as RamPolicy.Verdict.CanRun).contextLength
        _state.value = ModelState.Loading
        handedToChat = false
        awaitingFirstReply.set(0L)
        val earlierDeaths = marker.unfinished
        marker.begin()
        val id = loads.incrementAndGet()
        try {
            engine.load(config(file).let { if (it.contextLength > ctx) it.copy(contextLength = ctx) else it })
            // Loaded: back to the earlier count while the model sits idle (a background kill now isn't counted). The first
            // reply sets it again while it generates ([FirstReplyWatch]); every failure below clears it.
            marker.restore(earlierDeaths)
            awaitingFirstReply.set(id)
            onReady(FirstReplyWatch(engine, id), spec)
            handedToChat = true
            _state.value = ModelState.Ready
        } catch (e: CancellationException) {
            awaitingFirstReply.set(0L)
            marker.finished()
            throw e
        } catch (t: Throwable) {
            // Any failure that comes back (an exception, or an Error such as OutOfMemoryError or UnsatisfiedLinkError from
            // the native load) is a normal failure, not a crash: clear the marker and show Try again. Only a load that
            // never returns (the process was killed) leaves the marker set. If the load worked but onReady threw, the model
            // is still loaded: release it. handedToChat stays false, so Try again reloads even if the release threw.
            awaitingFirstReply.set(0L)
            marker.finished()
            onUnavailable()
            _state.value = ModelState.Failed(ModelState.Reason.LOAD, t.message ?: t.javaClass.simpleName)
            unloadQuietly()
        }
    }

    /**
     * [LlmEngine.unload] after a failed load: a throw from it is dropped (the state is already Failed; [handedToChat] is
     * false, so Try again loads again instead of trusting [LlmEngine.isLoaded]); cancellation isn't.
     */
    private suspend fun unloadQuietly() {
        try {
            engine.unload()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Nothing else to do: the next Try again loads again (LlamaCppEngine.load frees a handle it still holds).
        }
    }

    /** [ModelDownloader]'s partial file for [spec]: `<dir>/<fileName>.part`. */
    private fun partFile(): File = File(dir, spec.fileName + ".part")

    private fun partBytes(): Long = partFile().let { if (it.isFile) it.length() else 0L }

    companion object {
        /** `ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL`: in the foreground, and the system is about to kill. */
        const val TRIM_MEMORY_RUNNING_CRITICAL = 15

        /** `ComponentCallbacks2.TRIM_MEMORY_COMPLETE`: in the background and next in line to be killed. */
        const val TRIM_MEMORY_COMPLETE = 80

        /** True for the trim levels that release the model ([onTrimMemory]); the moderate and low levels keep it. */
        fun unloadsOnTrim(level: Int): Boolean = level == TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_COMPLETE
    }
}
