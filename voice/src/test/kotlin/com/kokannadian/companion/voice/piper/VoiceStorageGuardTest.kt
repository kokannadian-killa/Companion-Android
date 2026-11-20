package com.kokannadian.companion.voice.piper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

/** Fake volume for [VoiceStorageGuard]: set the figures, or make a call throw. Records allocateBytes calls. */
class FakeVoiceStorage(
    var allocatable: Long = Long.MAX_VALUE,
    var usable: Long = Long.MAX_VALUE,
    var total: Long = 0L,
    var askThrows: Exception? = null,
    var allocateThrows: Exception? = null,
    var usableThrows: Exception? = null,
    var totalThrows: Exception? = null,
) : VoiceStorage {
    val allocations = mutableListOf<Long>()

    override fun allocatableBytes(dir: File): Long {
        askThrows?.let { throw it }
        return allocatable
    }

    override fun allocateBytes(
        dir: File,
        bytes: Long,
    ) {
        allocateThrows?.let { throw it }
        allocations += bytes
    }

    override fun usableBytes(dir: File): Long {
        usableThrows?.let { throw it }
        return usable
    }

    override fun totalBytes(dir: File): Long {
        totalThrows?.let { throw it }
        return total
    }
}

class VoiceStorageGuardTest {
    private val dir = File("unused")
    private val gb = 1_000_000_000L

    @Test fun `margin is 500 MB on small volumes and 10 percent on large ones`() {
        assertEquals(500_000_000L, VoiceStorageGuard.marginBytes(0L))
        assertEquals(500_000_000L, VoiceStorageGuard.marginBytes(4 * gb)) // 10% = 400 MB < floor
        assertEquals(500_000_000L, VoiceStorageGuard.marginBytes(5 * gb)) // exactly the floor
        assertEquals(6_400_000_000L, VoiceStorageGuard.marginBytes(64 * gb))
        assertEquals(12_800_000_000L, VoiceStorageGuard.marginBytes(128 * gb))
        assertEquals(500_000_000L, VoiceStorageGuard.marginBytes(-1L)) // a broken figure never lowers the floor
        assertEquals(64_000_000L + 6_400_000_000L, VoiceStorageGuard.neededBytes(64_000_000L, 64 * gb))
        assertEquals(Long.MAX_VALUE, VoiceStorageGuard.neededBytes(Long.MAX_VALUE, 0L)) // no overflow
    }

    @Test fun `enough space asks StorageManager to allocate download plus margin`() {
        val s = FakeVoiceStorage(allocatable = 10 * gb, total = 64 * gb)
        assertEquals(VoiceStorageGuard.Result.Enough, VoiceStorageGuard.check(s, dir, 64_000_000L))
        assertEquals(listOf(6_464_000_000L), s.allocations)
    }

    @Test fun `short space says how much and allocates nothing`() {
        val s = FakeVoiceStorage(allocatable = 6 * gb, total = 64 * gb)
        assertEquals(VoiceStorageGuard.Result.Short(464_000_000L), VoiceStorageGuard.check(s, dir, 64_000_000L))
        assertTrue(s.allocations.isEmpty())
    }

    @Test fun `no allocation when only checking`() {
        val s = FakeVoiceStorage(allocatable = 10 * gb)
        assertEquals(VoiceStorageGuard.Result.Enough, VoiceStorageGuard.check(s, dir, 1L, allocate = false))
        assertTrue(s.allocations.isEmpty())
    }

    @Test fun `a throwing StorageManager falls back to usable space with the same margin, and the guard never throws`() {
        listOf(IOException("no volume"), SecurityException("denied"), IllegalArgumentException("bad uuid")).forEach { e ->
            val roomy = FakeVoiceStorage(askThrows = e, usable = 2 * gb)
            assertEquals(e.toString(), VoiceStorageGuard.Result.Enough, VoiceStorageGuard.check(roomy, dir, 64_000_000L))
            val tight = FakeVoiceStorage(askThrows = e, usable = 400_000_000L)
            assertEquals(VoiceStorageGuard.Result.Short(164_000_000L), VoiceStorageGuard.check(tight, dir, 64_000_000L))
        }
        // allocateBytes refusing (IOException: can't free that much) also falls back
        val refused = FakeVoiceStorage(allocatable = 10 * gb, allocateThrows = IOException("ENOSPC"), usable = 100_000_000L)
        assertTrue(VoiceStorageGuard.check(refused, dir, 64_000_000L) is VoiceStorageGuard.Result.Short)
        // everything throws: can't tell, so it refuses rather than risk filling the phone (and doesn't throw)
        val broken =
            FakeVoiceStorage(
                askThrows = SecurityException(),
                usableThrows = SecurityException(),
                totalThrows = SecurityException(),
            )
        assertEquals(VoiceStorageGuard.Result.Short(564_000_000L), VoiceStorageGuard.check(broken, dir, 64_000_000L))
        // total unknown: the 500 MB floor still applies
        val noTotal = FakeVoiceStorage(allocatable = 500_000_000L, totalThrows = IOException())
        assertEquals(VoiceStorageGuard.Result.Short(64_000_000L), VoiceStorageGuard.check(noTotal, dir, 64_000_000L))
    }
}
