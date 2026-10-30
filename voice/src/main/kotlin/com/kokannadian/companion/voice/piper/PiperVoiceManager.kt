package com.kokannadian.companion.voice.piper

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Install state of one Piper voice, for the settings list. */
sealed interface PiperInstallState {
    /** [partialBytes] > 0 means an earlier download was cancelled and will resume. */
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

    data class Failed(
        val message: String,
    ) : PiperInstallState
}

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
) {
    private val jobs = mutableMapOf<String, Job>()
    private val _states = MutableStateFlow(voices.associate { it.id to diskState(it) })

    /** Install state per offered voice id. */
    val states: StateFlow<Map<String, PiperInstallState>> = _states.asStateFlow()

    private val sharedDir get() = File(root, "shared")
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
    @Synchronized
    fun download(approval: ApprovedDownload): Job? {
        val request = approval.request
        if (request.owner !== this || !approval.used.compareAndSet(false, true)) return null
        val voice = request.voice
        if (jobs[voice.id]?.isActive == true) return null
        val total = request.totalBytes
        set(voice.id, PiperInstallState.Downloading(0, total))
        val job =
            scope.launch {
                try {
                    install(voice, request.files, total)
                    set(voice.id, PiperInstallState.Installed)
                } catch (c: CancellationException) {
                    set(voice.id, PiperInstallState.NotInstalled(partialBytes(voice)))
                    throw c
                } catch (e: Exception) {
                    set(voice.id, PiperInstallState.Failed(e.message ?: "Download failed"))
                }
            }
        jobs[voice.id] = job
        return job
    }

    /** Cancels a running download; the partial file is kept so a later approved download resumes. */
    @Synchronized
    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
    }

    /** Disclosure for removing [id], or null if nothing is on disk for it. */
    fun requestRemoval(id: String): RemovalRequest? {
        val voice = voice(id) ?: return null
        val dir = File(root, id)
        if (!dir.exists()) return null
        return RemovalRequest(voice, dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }, this)
    }

    /**
     * Deletes only [ConfirmedRemoval]'s voice folder (and the shared dictionary once no other voice is on disk).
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
        withContext(Dispatchers.IO) {
            File(root, id).deleteRecursively()
            val othersOnDisk = voices.any { it.id != id && File(root, it.id).exists() }
            if (!othersOnDisk) sharedDir.deleteRecursively()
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
        withContext(Dispatchers.IO) {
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

    private fun diskState(voice: PiperVoice): PiperInstallState {
        val dir = File(root, voice.id)
        val ok =
            File(dir, MARKER).isFile &&
                File(dir, MARKER).readText() == voice.model?.sha256 &&
                voice.files.all { File(dir, it.name).length() == it.sizeBytes } &&
                lexicon.isFile
        return if (ok) PiperInstallState.Installed else PiperInstallState.NotInstalled(partialBytes(voice))
    }

    private fun partialBytes(voice: PiperVoice): Long =
        File(root, voice.id).listFiles()?.filter { it.isFile && it.name != MARKER }?.sumOf { it.length() } ?: 0L

    private fun set(
        id: String,
        state: PiperInstallState,
    ) = _states.update { it + (id to state) }

    companion object {
        const val LEXICON_FILE = "lexicon.txt"
        private const val MARKER = ".installed"
    }
}
