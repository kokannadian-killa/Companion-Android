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
}
