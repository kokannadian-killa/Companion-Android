package com.kokannadian.companion.voice.piper

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.concurrent.atomic.AtomicBoolean

/** Install state of one Piper voice, for the settings list. */
sealed interface PiperInstallState {
    /** [partialBytes] > 0: files of an unfinished download are on disk (it resumes, or "Clear partial download"). */
    data class NotInstalled(
        val partialBytes: Long = 0,
    ) : PiperInstallState

    data class Downloading(
        val bytes: Long,
        val totalBytes: Long,
    ) : PiperInstallState {
        val fraction: Float get() = if (totalBytes <= 0) 0f else (bytes.toFloat() / totalBytes).coerceIn(0f, 1f)
    }

    data object Installed : PiperInstallState

    /**
     * A failed download. After a network or IO interruption what arrived is kept ([partialBytes] > 0) and Try again
     * resumes it; after a checksum mismatch, an invalid file or the free-space refusal it was deleted (0, unless some
     * of it couldn't be).
     */
    data class Failed(
        val message: String,
        val partialBytes: Long = 0,
    ) : PiperInstallState
}

/** Bytes of an unfinished download on disk for this state (0 when installed, downloading or nothing is there). */
val PiperInstallState.partialBytes: Long
    get() =
        when (this) {
            is PiperInstallState.NotInstalled -> partialBytes
            is PiperInstallState.Failed -> partialBytes
            else -> 0L
        }

/** Ids of the voices that are fully installed in [this] (a [PiperVoiceManager.states] value). */
fun Map<String, PiperInstallState>.installedIds(): Set<String> = filterValues { it == PiperInstallState.Installed }.keys

/** Files sherpa-onnx needs to load an installed voice. */
data class PiperVoiceFiles(
    val model: File,
    val tokens: File,
    val lexicon: File,
)

/**
 * What the approval dialog must show before anything is downloaded. Only the UI calls [approve], after the
 * user taps "Download"; [PiperVoiceManager.download] accepts nothing else, so there is no download path that
 * skips the user's approval.
 */
class DownloadRequest internal constructor(
    val voice: PiperVoice,
    /** Every file that will be fetched, with its URL, size and pinned SHA-256. */
    val files: List<VoiceFile>,
    internal val owner: PiperVoiceManager,
) {
    val totalBytes: Long get() = files.sumOf { it.sizeBytes }

    /** Source pages to show: the voice repository, plus the dictionary repository if it is part of this download. */
    val sourceUrls: List<String>
        get() =
            listOf(voice.sourceUrl) +
                if (files.any { it.name == PiperVoiceCatalog.DICTIONARY.name }) listOf(PiperVoiceCatalog.DICTIONARY_SOURCE) else emptyList()

    val licenses: List<String>
        get() {
            val needsDictionary = files.any { it.name == PiperVoiceCatalog.DICTIONARY.name }
            return listOf(voice.license) + if (needsDictionary) listOf(PiperVoiceCatalog.DICTIONARY_LICENSE) else emptyList()
        }

    /** Call only from the user's explicit "Download" tap in the approval dialog. */
    fun approve(): ApprovedDownload = ApprovedDownload(this)
}

/** Proof that the user approved [request]. Single use. */
class ApprovedDownload internal constructor(
    val request: DownloadRequest,
) {
    internal val used = AtomicBoolean(false)
}

/** What the removal confirmation must show. [confirm] only from the user's "Remove" tap. */
class RemovalRequest internal constructor(
    val voice: PiperVoice,
    val bytes: Long,
    internal val owner: PiperVoiceManager,
) {
    fun confirm(): ConfirmedRemoval = ConfirmedRemoval(this)
}

class ConfirmedRemoval internal constructor(
    val request: RemovalRequest,
)

/** What the "Clear partial download" confirmation must show. [confirm] only from the user's "Clear" tap. */
class PartialClearRequest internal constructor(
    val voice: PiperVoice,
    val bytes: Long,
    internal val owner: PiperVoiceManager,
) {
    fun confirm(): ConfirmedPartialClear = ConfirmedPartialClear(this)
}

class ConfirmedPartialClear internal constructor(
    val request: PartialClearRequest,
)

/**
 * Downloads, verifies, lists and removes Piper voice data under [root] (on Android: `noBackupFilesDir/piper`,
 * so voices never go into cloud backups). Layout: `<root>/<voiceId>/{model.onnx,tokens.txt,.installed}` and
 * `<root>/shared/{cmudict.dict,lexicon.txt}`.
 */
class PiperVoiceManager(
    private val root: File,
    private val scope: CoroutineScope,
    private val downloader: VoiceDataDownloader = VoiceDataDownloader(),
    val voices: List<PiperVoice> = PiperVoiceCatalog.offered(),
    /** Where file work and the Cancel cleanup run (default [Dispatchers.IO]); tests inject theirs to stay deterministic. */
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** Free space for the guard before each download ([VoiceStorageGuard]); the app passes StorageManager's. */
    private val storage: VoiceStorage = VoiceStorage.UNLIMITED,
    /** Headroom on top of a download, from the volume's total bytes; the app passes chat's `StorageCheck::marginBytes`. */
    private val marginBytes: (Long) -> Long = VoiceStorageGuard.NO_MARGIN,
) {
    private val jobs = mutableMapOf<String, Job>() // guarded by this

    /** Downloads (running or queued) that fetch the shared dictionary, by voice id. Guarded by this. */
    private val dictionaryJobs = mutableMapOf<String, Job>()
    private val _states = MutableStateFlow(voices.associate { it.id to diskState(it) })

    /** Install state per offered voice id. */
    val states: StateFlow<Map<String, PiperInstallState>> = _states.asStateFlow()

    private val sharedDir get() = File(root, SHARED_DIR)
    private val lexicon get() = File(sharedDir, LEXICON_FILE)

    fun voice(id: String): PiperVoice? = voices.firstOrNull { it.id == id }

    fun isInstalled(id: String): Boolean = _states.value[id] == PiperInstallState.Installed

    /** The disclosure for [id], or null if it isn't offered or is already installed / downloading. Downloads nothing. */
    fun requestDownload(id: String): DownloadRequest? {
        val voice = voice(id) ?: return null
        if (_states.value[id] is PiperInstallState.Installed || _states.value[id] is PiperInstallState.Downloading) return null
        val files = voice.files + if (lexicon.isFile) emptyList() else listOf(PiperVoiceCatalog.DICTIONARY)
        return DownloadRequest(voice, files, this)
    }

    /** Starts the approved download. Returns null if [approval] was already used or belongs to another manager. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Synchronized
    fun download(approval: ApprovedDownload): Job? {
        val request = approval.request
        if (request.owner !== this || !approval.used.compareAndSet(false, true)) return null
        val voice = request.voice
        if (jobs[voice.id]?.isActive == true) return null
        val total = request.totalBytes
        set(voice.id, PiperInstallState.Downloading(0, total))
        val job =
            // Even cancellation before the first dispatch must enter try/finally, so the card always leaves Downloading.
            scope.launch(start = CoroutineStart.ATOMIC) {
                var installed = false
                var discard = false // true: what's on disk can't be resumed, so finally deletes it
                try {
                    // Free-space guard (StorageManager on IO): a download that would fill the phone never starts.
                    val room = withContext(io) { VoiceStorageGuard.check(storage, root, total, marginBytes) }
                    if (room is VoiceStorageGuard.Result.Short) {
                        discard = true // and an older partial goes too, freeing its space
                        throw VoiceDownloadException(VoiceStorageGuard.SHORT_MESSAGE)
                    }
                    install(voice, request.files, total)
                    installed = true
                    set(voice.id, PiperInstallState.Installed)
                } catch (c: CancellationException) {
                    throw c // the user's Cancel or the scope going away: what arrived is kept (finally)
                } catch (e: Exception) {
                    // The card's existing "Download failed" + Try again; speech stays on the system voice meanwhile.
                    discard = discard || !resumable(e)
                    set(voice.id, PiperInstallState.Failed(e.message ?: "Download failed"))
                } finally {
                    if (!installed) {
                        // Always runs, even for a cancel before the job ever ran (CoroutineStart.ATOMIC), so the card
                        // never stays on Downloading. Bad data, a full disk or the free-space refusal delete this
                        // download's partial and temp files; a network/IO interruption or a cancel keeps the `.part`
                        // files for Try again (Range) and deletes only the small rebuildable lexicon temp file.
                        withContext(NonCancellable + io) {
                            if (discard) cleanupDownload(voice) else cleanupTemporary(voice.id)
                            val now = _states.value[voice.id]
                            val left = (diskState(voice) as? PiperInstallState.NotInstalled)?.partialBytes ?: 0L
                            set(voice.id, if (now is PiperInstallState.Failed) now.copy(partialBytes = left) else diskState(voice))
                        }
                    }
                    val self = coroutineContext[Job]
                    synchronized(this@PiperVoiceManager) {
                        if (jobs[voice.id] === self) jobs.remove(voice.id)
                        if (dictionaryJobs[voice.id] === self) dictionaryJobs.remove(voice.id)
                    }
                }
            }
        jobs[voice.id] = job
        if (request.files.any { it.name == PiperVoiceCatalog.DICTIONARY.name }) dictionaryJobs[voice.id] = job
        return job
    }

    /**
     * The user's Cancel on a running download: stops it and keeps what arrived (the `.part` files in `<root>/<id>/` and
     * `shared/cmudict.dict.part`), so the card shows **Resume download** (Range) and **Clear partial download**.
     * Returns the job (join it to wait until the card has left Downloading), or null if nothing was downloading.
     */
    @Synchronized
    fun cancel(id: String): Job? {
        val job = jobs[id]?.takeIf { it.isActive } ?: return null
        job.cancel()
        return job
    }

    /**
     * Disclosure for "Clear partial download" on [id], or null when there is nothing to clear: not offered, installed,
     * downloading, or no partial files. Deletes nothing.
     */
    fun requestClearPartial(id: String): PartialClearRequest? {
        val voice = voice(id) ?: return null
        val state = _states.value[id]
        if (state is PiperInstallState.Installed || state is PiperInstallState.Downloading) return null
        if (synchronized(this) { jobs[id]?.isActive == true }) return null
        val bytes = partialBytes(voice)
        if (bytes <= 0) return null
        return PartialClearRequest(voice, bytes, this)
    }

    /**
     * Deletes the unfinished download's files for the confirmed voice, only inside `<root>/<id>/`. Refuses (false) if
     * the request is another manager's, a download for it is running, or the voice is installed.
     */
    suspend fun clearPartial(confirmed: ConfirmedPartialClear): Boolean {
        val request = confirmed.request
        if (request.owner !== this) return false
        val voice = request.voice
        val cleared =
            withContext(io) {
                synchronized(this@PiperVoiceManager) {
                    // Under the lock, so no download can start for this voice while its files are being deleted.
                    if (jobs[voice.id]?.isActive == true) false else deletePartialFiles(voice)
                }
            }
        if (cleared) set(voice.id, diskState(voice))
        return cleared
    }

    /** Disclosure for removing [id], or null if nothing is on disk for it. */
    fun requestRemoval(id: String): RemovalRequest? {
        val voice = voice(id) ?: return null
        val dir = File(root, id)
        if (!dir.exists()) return null
        return RemovalRequest(voice, dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }, this)
    }

    /**
     * Deletes only [ConfirmedRemoval]'s voice folder (and the shared folder once no other voice is on disk and no other
     * download needs the dictionary; otherwise only `shared/cmudict.dict.part`, under the same rule as [cancel]).
     * Never touches anything outside [root].
     */
    suspend fun remove(confirmed: ConfirmedRemoval): Boolean {
        val request = confirmed.request
        if (request.owner !== this) return false
        val id = request.voice.id
        synchronized(this) { jobs.remove(id) }?.let {
            it.cancel()
            it.join()
        }
        withContext(io) {
            File(root, id).deleteRecursively()
            val othersOnDisk = voices.any { it.id != id && File(root, it.id).exists() }
            if (!othersOnDisk && !otherDownloadNeedsDictionary(id)) sharedDir.deleteRecursively() else deleteSharedPartial(id)
        }
        set(id, PiperInstallState.NotInstalled())
        return true
    }

    /** Files for an installed voice, or null. */
    fun installedFiles(id: String): PiperVoiceFiles? {
        val voice = voice(id) ?: return null
        if (diskState(voice) != PiperInstallState.Installed) return null
        val dir = File(root, id)
        return PiperVoiceFiles(File(dir, PiperVoice.MODEL_FILE), File(dir, PiperVoice.TOKENS_FILE), lexicon)
    }

    private suspend fun install(
        voice: PiperVoice,
        files: List<VoiceFile>,
        total: Long,
    ) {
        val dir = File(root, voice.id)
        var done = 0L
        for (file in files) {
            val into = if (file.name == PiperVoiceCatalog.DICTIONARY.name) sharedDir else dir
            val before = done
            downloader.download(file, into) { bytes -> set(voice.id, PiperInstallState.Downloading(before + bytes, total)) }
            done += file.sizeBytes
        }
        withContext(io) {
            if (!lexicon.isFile) buildLexicon()
            File(dir, MARKER).writeText(voice.model?.sha256.orEmpty())
        }
    }

    private fun buildLexicon() {
        val dict = File(sharedDir, PiperVoiceCatalog.DICTIONARY.name)
        val tmp = File(sharedDir, "$LEXICON_FILE.tmp")
        dict.bufferedReader().use { input -> tmp.bufferedWriter().use { out -> CmudictLexicon.build(input, out) } }
        if (!tmp.renameTo(lexicon)) throw VoiceDownloadException("Could not write the pronunciation lexicon")
        dict.delete() // only the converted lexicon is needed
    }

    /**
     * What's on disk for [voice]. Never throws: an unreadable marker or folder (an I/O error, a storage permission
     * refused) counts as not installed, so the voice list still shows and speech falls back to the system voice.
     */
    private fun diskState(voice: PiperVoice): PiperInstallState {
        val ok =
            try {
                val dir = File(root, voice.id)
                File(dir, MARKER).isFile &&
                    File(dir, MARKER).readText() == voice.model?.sha256 &&
                    voice.files.all { File(dir, it.name).length() == it.sizeBytes } &&
                    lexicon.isFile
            } catch (e: Exception) {
                false
            }
        if (ok) return PiperInstallState.Installed
        val partial =
            try {
                partialBytes(voice)
            } catch (e: Exception) {
                0L
            }
        return PiperInstallState.NotInstalled(partial)
    }

    /**
     * The voice's own download folder, or null if [voice] isn't one of ours or its id could point anywhere else
     * (path separators, "..", the shared folder, or a folder that resolves outside [root]).
     */
    private fun voiceDir(voice: PiperVoice): File? {
        if (voices.none { it.id == voice.id } || !SAFE_ID.matches(voice.id) || voice.id == SHARED_DIR) return null
        val rootDir = root.canonicalFile
        val dir = File(rootDir, voice.id)
        if (Files.isSymbolicLink(dir.toPath())) return dir // only the link itself is ever deleted
        return dir.takeIf { it.canonicalFile.parentFile == rootDir }
    }

    /**
     * Deletes the partial and temporary files of an unfinished download: regular files and links directly in the
     * voice's own folder, then the folder if it's empty. Never follows links, never descends into sub-folders, never
     * touches `shared/` or another voice. Refuses (false) for an installed voice; use [remove] for that.
     */
    private fun deletePartialFiles(voice: PiperVoice): Boolean {
        val dir = voiceDir(voice) ?: return false
        if (diskState(voice) == PiperInstallState.Installed) return false
        val path = dir.toPath()
        if (Files.isSymbolicLink(path)) {
            Files.deleteIfExists(path) // the link, never what it points to
            return true
        }
        if (!dir.exists()) return true
        dir.listFiles()?.forEach { f ->
            val p = f.toPath()
            if (Files.isSymbolicLink(p) || Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) Files.deleteIfExists(p)
        }
        dir.delete() // only succeeds when empty
        return true
    }

    /**
     * After bad data, a full disk or the free-space refusal: deletes the attempt's partial and temp files (the voice's
     * own folder, plus the shared dictionary partial under [deleteSharedPartial]'s rule). Best effort per location: an
     * inaccessible file must not prevent cleanup of the other temporary files.
     */
    private fun cleanupDownload(voice: PiperVoice) {
        try {
            deletePartialFiles(voice)
        } catch (_: Exception) {
            // Disk/permissions failure: don't replace the original failure or cancellation with a cleanup failure.
        }
        try {
            deleteSharedPartial(voice.id)
        } catch (_: Exception) {
            // Never touch another active dictionary download or a finished shared lexicon.
        }
    }

    /**
     * Whether a failed attempt's files can be resumed: a network or IO interruption (an HTTP error, a dropped connection,
     * a timeout, a read cut off). Not invalid data ([VoiceDataInvalidException]), a full disk (resuming would only fill
     * it again; its space is freed instead) or any other error (a dictionary that won't convert, a bug).
     */
    private fun resumable(e: Exception): Boolean = e is IOException && e !is VoiceDataInvalidException && !isDiskFull(e)

    private fun isDiskFull(e: Throwable): Boolean =
        generateSequence(e) { it.cause }.take(MAX_CAUSES).any { t ->
            val m = t.message.orEmpty()
            "ENOSPC" in m || "No space left" in m
        }

    /**
     * After a resumable failure or a cancel: deletes only `shared/lexicon.txt.tmp` (built on the phone from the finished
     * dictionary, small, and rebuilt from scratch next time, so keeping it would only take space), unless another
     * voice's download needs the dictionary. Keeps every `.part`. Best effort; never throws.
     */
    private fun cleanupTemporary(id: String) {
        try {
            synchronized(this) {
                if (otherDownloadNeedsDictionary(id)) return
                deleteFileOrLink(File(sharedDir, "$LEXICON_FILE.tmp"))
            }
        } catch (_: Exception) {
            // Disk/permissions failure: don't replace the original failure or cancellation with a cleanup failure.
        }
    }

    /** Deletes [file] if it's a regular file or a link (the link itself, never what it points to). */
    private fun deleteFileOrLink(file: File) {
        val p = file.toPath()
        if (Files.isSymbolicLink(p) || Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) Files.deleteIfExists(p)
    }

    private fun otherDownloadNeedsDictionary(id: String): Boolean =
        synchronized(this) { dictionaryJobs.any { (other, job) -> other != id && job.isActive } }

    /**
     * Deletes `shared/cmudict.dict.part` and `shared/lexicon.txt.tmp` unless another voice's running or
     * queued download needs the dictionary. Never the finished `cmudict.dict` or the lexicon; never follows a link.
     */
    private fun deleteSharedPartial(id: String) {
        synchronized(this) {
            if (otherDownloadNeedsDictionary(id)) return
            deleteFileOrLink(File(sharedDir, PiperVoiceCatalog.DICTIONARY.name + PART_SUFFIX))
            deleteFileOrLink(File(sharedDir, "$LEXICON_FILE.tmp"))
        }
    }

    /** Size of the regular files directly in the voice's own folder (links aren't followed). */
    private fun partialBytes(voice: PiperVoice): Long {
        val dir = voiceDir(voice)?.takeUnless { Files.isSymbolicLink(it.toPath()) } ?: return 0L
        return dir
            .listFiles()
            ?.filter { it.name != MARKER && Files.isRegularFile(it.toPath(), LinkOption.NOFOLLOW_LINKS) }
            ?.sumOf { it.length() } ?: 0L
    }

    private fun set(
        id: String,
        state: PiperInstallState,
    ) = _states.update { it + (id to state) }

    companion object {
        const val LEXICON_FILE = "lexicon.txt"
        private const val MARKER = ".installed"
        private const val SHARED_DIR = "shared"
        private const val PART_SUFFIX = ".part" // VoiceDataDownloader's unfinished-download suffix
        private const val MAX_CAUSES = 8
        private val SAFE_ID = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
    }
}
