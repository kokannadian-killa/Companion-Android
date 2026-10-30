package com.kokannadian.companion.chat.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** docs/REPORTING.md §9: store round-trips, survives re-creation, and the 200 cap never drops old reports. */
class ReportStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun report(
        n: Int,
        note: String? = null,
    ) = ChatReport(
        id = "00000000-0000-0000-0000-%012d".format(n),
        createdAtMillis = 1_000L + n,
        category = ReportCategory.HARMFUL,
        note = note,
        replyText = "reply $n with \"quotes\"\nand a newline ✨",
        promptText = "prompt $n",
        verdict = "Allow",
        modelId = "echo",
        appVersion = "0.0.1+abc",
    )

    @Test fun saveListGetDeleteDeleteAllRoundTrip() {
        val dir = tmp.newFolder("reports")
        val store = ReportStore(dir)
        val a = report(1, note = "rude")
        val b = report(2)
        assertTrue(store.save(a) is SaveResult.Saved)
        assertTrue(store.save(b) is SaveResult.Saved)
        assertEquals(listOf(b, a), store.list()) // newest first
        assertEquals(a, store.get(a.id))
        assertTrue(store.delete(a.id))
        assertNull(store.get(a.id))
        assertEquals(listOf(b), store.list())
        store.save(a)
        assertEquals(2, store.deleteAll())
        assertTrue(store.list().isEmpty())
        assertEquals(0, dir.listFiles()!!.size) // the folder is empty
    }

    @Test fun reportsPersistAcrossStoreRecreation() {
        val dir = tmp.newFolder("reports")
        ReportStore(dir).save(report(7, note = "note"))
        val reopened = ReportStore(dir) // like a process restart
        assertEquals(listOf(report(7, note = "note")), reopened.list())
    }

    @Test fun openedInEmailIsRecordedAndPersists() {
        val dir = tmp.newFolder("reports")
        val r = report(3)
        ReportStore(dir).save(r)
        assertEquals(99L, ReportStore(dir).markOpenedInEmail(r.id, 99L)!!.sentAtMillis)
        assertEquals(99L, ReportStore(dir).get(r.id)!!.sentAtMillis)
    }

    @Test fun capBlocksSavingWithATypedErrorAndKeepsOldReports() {
        val dir = tmp.newFolder("reports")
        val store = ReportStore(dir)
        repeat(ReportStore.MAX_REPORTS) { assertTrue(store.save(report(it)) is SaveResult.Saved) }
        val r = store.save(report(9_999))
        assertEquals(SaveResult.CapReached(200), r)
        assertEquals(200, store.count())
        assertNotNull(store.get(report(0).id)) // oldest still there
        assertNull(store.get(report(9_999).id))
        // Updating an existing report is still allowed at the cap.
        assertTrue(store.markOpenedInEmail(report(0).id, 5L) != null)
        store.delete(report(0).id)
        assertTrue(store.save(report(9_999)) is SaveResult.Saved)
    }

    @Test fun damagedFileIsSkippedNotDeleted() {
        val dir = tmp.newFolder("reports")
        val bad = dir.resolve("broken.json").apply { writeText("{not json") }
        val store = ReportStore(dir)
        store.save(report(1))
        assertEquals(1, store.list().size)
        assertTrue(bad.exists())
    }

    @Test fun purgeOlderThanDeletesOnlyExpiredAndKeepsDamagedFiles() {
        val dir = tmp.newFolder("reports")
        val store = ReportStore(dir)
        val old = report(1).copy(createdAtMillis = 100)
        val fresh = report(2).copy(createdAtMillis = 200)
        store.save(old)
        store.save(fresh)
        java.io.File(dir, "broken.json").writeText("{not json")
        assertEquals(1, store.purgeOlderThan(200)) // strictly older than the cutoff
        assertEquals(listOf(fresh), store.list())
        assertTrue(java.io.File(dir, "broken.json").exists())
        assertEquals(0, store.purgeOlderThan(200))
    }

    @Test fun retentionIsNinetyDays() {
        assertEquals(90, ReportStore.RETENTION_DAYS)
        assertEquals(90L * 86_400_000L, ReportStore.RETENTION_MILLIS)
    }
}
