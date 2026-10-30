package com.kokannadian.companion.chat.report

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReportsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun saveListMarkOpenedDeleteAll() {
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        scope.runTest {
            var n = 0
            val repo =
                ReportsRepository(ReportStore(tmp.newFolder()), "0.0.1", scope, io = dispatcher, clock = { 42L }, newId = { "id-${n++}" })
            val ctx = ReplyContext("hi", "Allow", "echo")
            assertNull(repo.save(ReportForm("reply", "hi"), ctx)) // no reason yet
            val saved = repo.save(ReportForm("reply", "hi", category = ReportCategory.MANIPULATIVE), ctx) as SaveResult.Saved
            assertEquals("id-0", saved.report.id)
            assertEquals(42L, saved.report.createdAtMillis)
            assertEquals("0.0.1", saved.report.appVersion)
            assertEquals(listOf(saved.report), repo.reports.value)
            repo.markOpenedInEmail("id-0")
            assertEquals(
                42L,
                repo.reports.value
                    .single()
                    .sentAtMillis,
            )
            assertEquals(1, repo.deleteAll())
            assertTrue(repo.reports.value.isEmpty())
        }
    }

    @Test fun reportsOlderThanNinetyDaysAreDeletedOnStartAndBeforeSave() {
        val day = 86_400_000L
        val now = 1_000L * day
        val dir = tmp.newFolder()
        val store = ReportStore(dir)

        fun r(
            id: String,
            at: Long,
        ) = ChatReport(id, at, ReportCategory.OTHER, "n", "reply", null, "Allow", "echo", "0.0.1")
        store.save(r("expired", now - 91 * day))
        store.save(r("kept", now - 89 * day))
        val dispatcher = StandardTestDispatcher()
        val scope = TestScope(dispatcher)
        scope.runTest {
            var clock = now
            val repo = ReportsRepository(store, "0.0.1", scope, io = dispatcher, clock = { clock }, newId = { "new" })
            testScheduler.advanceUntilIdle()
            assertEquals(listOf("kept"), repo.reports.value.map { it.id }) // purged on start
            clock = now + 2 * day // "kept" is now 91 days old
            repo.save(ReportForm("reply", "hi", category = ReportCategory.HARMFUL), ReplyContext("hi", "Allow", "echo"))
            assertEquals(listOf("new"), repo.reports.value.map { it.id }) // purged before save
        }
    }
}
