package com.kokannadian.companion.chat.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * Buyer-initiated, resumable model download with SHA-256 verification. The only network code in :chat.
 * Writes to `<dir>/<fileName>.part`, renames only after the hash matches. A short read keeps the .part (resume);
 * a wrong size or hash deletes it and throws [ModelChecksumException] (never loaded, never retried silently).
 */
class ModelDownloader(
    private val open: (URL, Long) -> Pair<InputStream, Long>,
) {
    /** Real HTTP with `CompanionApp/<versionName>` instead of the platform default (device model + Android version). */
    constructor(userAgent: String = userAgent(null)) : this({ url, from -> httpOpen(url, from, userAgent) })

    suspend fun download(
        spec: ModelSpec,
        dir: File,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): File =
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val target = File(dir, spec.fileName)
            if (target.isFile && target.length() == spec.sizeBytes && sha256(target) == spec.sha256) return@withContext target
            val part = File(dir, spec.fileName + ".part")
            var have = if (part.isFile) part.length() else 0L
            if (have > spec.sizeBytes) {
                part.delete()
                have = 0L
            }
            val (input, offset) = open(URL(spec.url), have)
            if (offset == 0L && have > 0) { // server ignored Range
                part.delete()
                have = 0L
            }
            input.use { ins ->
                java.io.FileOutputStream(part, have > 0).use { out ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = ins.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        have += n
                        onProgress(have, spec.sizeBytes)
                    }
                }
            }
            // A short read (connection dropped without an error) keeps the .part so the next attempt resumes.
            if (have < spec.sizeBytes) throw LlmException("Download incomplete: $have of ${spec.sizeBytes} bytes")
            val actual = if (have == spec.sizeBytes) sha256(part) else "size $have"
            if (actual != spec.sha256) {
                part.delete()
                throw ModelChecksumException("Checksum mismatch for ${spec.fileName}: $actual")
            }
            if (!part.renameTo(target)) throw LlmException("Could not move ${part.name} into place")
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

        /** Generic User-Agent with no device or OS details (same rule as :voice's DownloadUserAgent). */
        fun userAgent(versionName: String?): String {
            val v = versionName.orEmpty().filter { it.isLetterOrDigit() || it in ".+-_" }.take(40)
            return "CompanionApp/${v.ifEmpty { "unknown" }}"
        }

        internal fun httpOpen(
            url: URL,
            from: Long,
            userAgent: String,
        ): Pair<InputStream, Long> {
            val c = url.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", userAgent)
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
            val code = c.responseCode
            if (code !in 200..299) throw LlmException("Download failed: HTTP $code")
            return c.inputStream to (if (code == 206) from else 0L)
        }
    }
}
