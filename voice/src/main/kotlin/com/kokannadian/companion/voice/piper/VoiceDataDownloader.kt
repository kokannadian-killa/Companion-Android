package com.kokannadian.companion.voice.piper

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** A download that didn't finish: a network or IO interruption, so what arrived is kept for a resume. */
open class VoiceDownloadException(
    message: String,
) : IOException(message)

/**
 * The data itself is wrong (larger than its pinned size, or its size or SHA-256 doesn't match the pin), so what's on
 * disk can't be resumed: the downloader has deleted that `.part`, and PiperVoiceManager deletes the rest of the attempt.
 */
class VoiceDataInvalidException(
    message: String,
) : VoiceDownloadException(message)

/** An opened HTTP body. [offset] is where it starts (0 if the server ignored our Range request). */
class OpenedDownload(
    val stream: InputStream,
    val offset: Long,
)

/**
 * Resumable, cancellable download of one pinned [VoiceFile] with SHA-256 verification. Same pattern as :chat's
 * ModelDownloader (copied, not shared): writes `<name>.part`, resumes with a Range request,
 * and renames into place only after size and hash match. A mismatch deletes the partial file
 * ([VoiceDataInvalidException]). A network or IO error ([VoiceDownloadException] or any other IOException) or
 * cancelling the coroutine keeps the `.part`, and the next download resumes it (PiperVoiceManager keeps it too).
 *
 * Only voice *data* goes through here (model weights, tokens, dictionary); code is never downloaded.
 */
class VoiceDataDownloader(
    /** Where the blocking transfer runs; tests pass their own dispatcher so nothing waits on the real IO pool. */
    private val io: CoroutineDispatcher,
    private val open: (url: String, from: Long) -> OpenedDownload,
) {
    /** [open] on the real IO pool. */
    constructor(open: (url: String, from: Long) -> OpenedDownload) : this(Dispatchers.IO, open)

    /** Real HTTP. [userAgent] replaces the platform default, which names the device model and Android version. */
    constructor(userAgent: String = DownloadUserAgent.of(null)) : this(Dispatchers.IO, { url, from -> httpOpen(url, from, userAgent) })

    suspend fun download(
        file: VoiceFile,
        dir: File,
        onProgress: (bytes: Long) -> Unit = {},
    ): File =
        withContext(io) {
            require(file.isPinned) { "refusing an unpinned file: ${file.name}" }
            dir.mkdirs()
            val target = File(dir, file.name)
            if (target.isFile && target.length() == file.sizeBytes && sha256(target) == file.sha256) {
                onProgress(file.sizeBytes)
                return@withContext target
            }
            val part = File(dir, file.name + ".part")
            var have = if (part.isFile) part.length() else 0L
            if (have > file.sizeBytes) {
                part.delete()
                have = 0L
            }
            if (have < file.sizeBytes) {
                val opened = open(file.url, have)
                if (opened.offset == 0L && have > 0) { // server ignored Range: start over
                    part.delete()
                    have = 0L
                }
                onProgress(have)
                opened.stream.use { ins ->
                    FileOutputStream(part, have > 0).use { out ->
                        val buf = ByteArray(256 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = ins.read(buf)
                            if (n < 0) break
                            if (have + n > file.sizeBytes) {
                                out.close()
                                part.delete()
                                throw VoiceDataInvalidException("${file.name} is larger than expected")
                            }
                            out.write(buf, 0, n)
                            have += n
                            onProgress(have)
                        }
                    }
                }
            }
            // A short HTTP body (including a clean EOF after the connection was cut) is an interruption, not
            // a checksum mismatch: keep the prefix for Range. Oversize or a full-sized wrong hash is invalid data.
            if (part.length() < file.sizeBytes) throw EOFException("${file.name}: the connection closed early")
            val actual = sha256(part)
            if (part.length() != file.sizeBytes || actual != file.sha256) {
                part.delete()
                throw VoiceDataInvalidException("Checksum mismatch for ${file.name}")
            }
            target.delete()
            if (!part.renameTo(target)) throw VoiceDownloadException("Could not move ${part.name} into place")
            target
        }

    companion object {
        fun sha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { ins ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        internal fun httpOpen(
            url: String,
            from: Long,
            userAgent: String,
        ): OpenedDownload {
            val c = URL(url).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", userAgent)
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
            val code = c.responseCode
            if (code !in 200..299) {
                c.disconnect()
                throw VoiceDownloadException("Download failed: HTTP $code")
            }
            return OpenedDownload(c.inputStream, if (code == 206) from else 0L)
        }
    }
}

/**
 * The generic User-Agent for voice-data downloads: `CompanionApp/<versionName>`. No device model, OS or
 * Android version (the platform default `Dalvik/... (Linux; U; Android ...; <model> Build/...)` leaks both).
 */
object DownloadUserAgent {
    const val PRODUCT = "CompanionApp"

    fun of(versionName: String?): String {
        val v = versionName.orEmpty().filter { it.isLetterOrDigit() || it in ".+-_" }.take(MAX_VERSION_CHARS)
        return "$PRODUCT/${v.ifEmpty { "unknown" }}"
    }

    private const val MAX_VERSION_CHARS = 40
}
