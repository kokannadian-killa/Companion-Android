package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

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
    ) : ModelState

    enum class Reason { DOWNLOAD, CHECKSUM, LOAD }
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
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<ModelState> = _state.asStateFlow()
    private val lock = Mutex()

    val file: File get() = File(dir, spec.fileName)

    /** Present and complete. The hash was checked before the file was moved into place, so it isn't re-hashed here. */
    val isInstalled: Boolean get() = file.isFile && file.length() == spec.sizeBytes

    /** On app start: load the model if it is already here, else wait for the user (no automatic download). */
    suspend fun start() =
        lock.withLock {
            when {
                !engineAvailable() -> _state.value = ModelState.Unavailable
                engine.isLoaded -> _state.value = ModelState.Ready
                isInstalled -> loadLocked()
                else -> _state.value = ModelState.NeedsDownload
            }
        }

    /**
     * The prompt to show, or null if there is nothing to ask (no native engine, already here, or busy). Reads only [state]
     * and the file, never [engineAvailable]: the UI calls this on the main thread and must not trigger the native
     * library load. [state] is NeedsDownload / Failed only once [start] or [download] (off Main) found the engine.
     */
    fun prompt(metered: Boolean): ModelDownloadPrompt? =
        when (_state.value) {
            ModelState.NeedsDownload, is ModelState.Failed -> if (!isInstalled) ModelDownloadPrompt(spec, metered) else null
            else -> null
        }

    /** Downloads (after approval) and loads. Network errors retry with backoff and resume; a bad hash stops at once. */
    suspend fun download(approved: ApprovedModelDownload) {
        require(approved.prompt.spec == spec) { "approval is for another model" }
        check(approved.used.compareAndSet(false, true)) { "approval already used" }
        lock.withLock {
            if (!engineAvailable()) {
                _state.value = ModelState.Unavailable
                return
            }
            if (!isInstalled) {
                var attempt = 1
                while (true) {
                    try {
                        _state.value = ModelState.Downloading(partBytes(), spec.sizeBytes, attempt)
                        downloader.download(spec, dir) { have, total -> _state.value = ModelState.Downloading(have, total, attempt) }
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ModelChecksumException) {
                        _state.value = ModelState.Failed(ModelState.Reason.CHECKSUM, e.message.orEmpty())
                        return
                    } catch (e: Exception) {
                        if (attempt >= attempts) {
                            _state.value = ModelState.Failed(ModelState.Reason.DOWNLOAD, e.message ?: e.javaClass.simpleName)
                            return
                        }
                        delay(backoffMs(attempt))
                        attempt++
                    }
                }
            }
            loadLocked()
        }
    }

    /** Releases the model; the chat goes back to Echo. */
    suspend fun unload() =
        lock.withLock {
            onUnavailable()
            engine.unload()
            _state.value = if (engineAvailable()) ModelState.NeedsDownload else ModelState.Unavailable
        }

    private suspend fun loadLocked() {
        _state.value = ModelState.Loading
        try {
            engine.load(config(file))
            onReady(engine, spec)
            _state.value = ModelState.Ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onUnavailable()
            _state.value = ModelState.Failed(ModelState.Reason.LOAD, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun partBytes(): Long = File(dir, spec.fileName + ".part").let { if (it.isFile) it.length() else 0L }
}
