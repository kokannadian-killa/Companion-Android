package com.kokannadian.companion.chat.report

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * The app's handle on [ReportStore]: file work off the main thread, and a [reports] list the Settings screen
 * observes. Everything stays on the device.
 */
class ReportsRepository(
    private val store: ReportStore,
    private val appVersion: String,
    scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val _reports = MutableStateFlow<List<ChatReport>>(emptyList())
    val reports: StateFlow<List<ChatReport>> = _reports.asStateFlow()

    init {
        scope.launch(io) {
            purgeExpired()
            _reports.value = store.list()
        }
    }

    /** 90-day auto-delete ([ReportStore.RETENTION_DAYS]); runs on start and before each save. */
    private fun purgeExpired(): Int = store.purgeOlderThan(clock() - ReportStore.RETENTION_MILLIS)

    /** Null if the form isn't complete (Save should have been disabled). */
    suspend fun save(
        form: ReportForm,
        context: ReplyContext,
    ): SaveResult? =
        withContext(io) {
            if (!form.canSave) return@withContext null
            val r = form.toReport(newId(), clock(), context, appVersion) ?: return@withContext null
            purgeExpired() // expired reports free up room under the cap first
            store.save(r).also { _reports.value = store.list() }
        }

    suspend fun get(id: String): ChatReport? = withContext(io) { store.get(id) }

    suspend fun delete(id: String) = withContext(io) { store.delete(id).also { _reports.value = store.list() } }

    suspend fun deleteAll() = withContext(io) { store.deleteAll().also { _reports.value = store.list() } }

    /** The user launched the send intent: status becomes "Opened in email". */
    suspend fun markOpenedInEmail(id: String) =
        withContext(io) { store.markOpenedInEmail(id, clock()).also { _reports.value = store.list() } }
}
