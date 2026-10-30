package com.kokannadian.companion.chat.report

import java.io.File

/** Result of [ReportStore.save]. */
sealed interface SaveResult {
    data class Saved(
        val report: ChatReport,
    ) : SaveResult

    /** Already [ReportStore.MAX_REPORTS] saved: nothing was written and nothing old was dropped. */
    data class CapReached(
        val max: Int,
    ) : SaveResult
}

/**
 * Saved reports, one JSON file per report in [dir] (the app passes `filesDir/reports`, which is app-private and not
 * backed up). Local files only: no network. Never deletes anything unless asked to.
 */
class ReportStore(
    private val dir: File,
    private val max: Int = MAX_REPORTS,
) {
    @Synchronized
    fun save(report: ChatReport): SaveResult {
        dir.mkdirs()
        val existing = file(report.id).exists()
        if (!existing && files().size >= max) return SaveResult.CapReached(max)
        write(report)
        return SaveResult.Saved(report)
    }

    /** Newest first. Unreadable files are skipped (and kept). */
    @Synchronized
    fun list(): List<ChatReport> = files().mapNotNull { read(it) }.sortedByDescending { it.createdAtMillis }

    @Synchronized
    fun get(id: String): ChatReport? = file(id).takeIf { it.exists() }?.let { read(it) }

    @Synchronized
    fun count(): Int = files().size

    @Synchronized
    fun delete(id: String): Boolean = file(id).delete()

    /** Deletes every saved report. @return how many were deleted. */
    @Synchronized
    fun deleteAll(): Int = files().count { it.delete() }

    /** The user launched the email intent for [id]; shown as "Opened in email". */
    @Synchronized
    fun markOpenedInEmail(
        id: String,
        atMillis: Long,
    ): ChatReport? {
        val r = get(id) ?: return null
        val updated = r.copy(sentAtMillis = atMillis)
        write(updated)
        return updated
    }

    private fun files(): List<File> = dir.listFiles { f -> f.isFile && f.name.endsWith(SUFFIX) }?.toList().orEmpty()

    private fun file(id: String): File {
        require(id.matches(ID_CHARS)) { "Bad report id" }
        return File(dir, id + SUFFIX)
    }

    private fun read(f: File): ChatReport? = runCatching { ChatReport.fromJson(f.readText()) }.getOrNull()

    private fun write(r: ChatReport) {
        val tmp = File(dir, r.id + ".tmp")
        tmp.writeText(r.toJson())
        if (!tmp.renameTo(file(r.id))) {
            file(r.id).writeText(r.toJson())
            tmp.delete()
        }
    }

    companion object {
        const val MAX_REPORTS = 200
        private const val SUFFIX = ".json"
        private val ID_CHARS = Regex("[A-Za-z0-9-]{1,64}")
    }
}
