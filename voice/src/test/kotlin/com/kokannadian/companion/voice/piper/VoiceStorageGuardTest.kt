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

    /** A fake margin rule (the real one is chat's StorageCheck.marginBytes, tested there). */
    private val twoGb: (Long) -> Long = { 2 * gb }
    private val halfGb: (Long) -> Long = { 500_000_000L }

    @Test fun `the margin function gets the volume's total and its result is added to the download`() {
        val seen = mutableListOf<Long>()
        val s = FakeVoiceStorage(allocatable = 10 * gb, total = 128 * gb)
        val recording: (Long) -> Long = { total ->
            seen += total
            2 * gb
        }
        val result = VoiceStorageGuard.check(s, dir, 64_000_000L, marginBytes = recording)
        assertEquals(VoiceStorageGuard.Result.Enough, result)
        assertEquals(listOf(128 * gb), seen)
        assertEquals(listOf(2_064_000_000L), s.allocations)
        assertEquals(Long.MAX_VALUE, VoiceStorageGuard.neededBytes(Long.MAX_VALUE, 500_000_000L)) // no overflow
        assertEquals(64_000_000L, VoiceStorageGuard.neededBytes(64_000_000L, -1L)) // a broken margin counts as 0
    }

    @Test fun `short space says how much and allocates nothing`() {
        val s = FakeVoiceStorage(allocatable = 1_900_000_000L, total = 64 * gb)
        assertEquals(VoiceStorageGuard.Result.Short(164_000_000L), VoiceStorageGuard.check(s, dir, 64_000_000L, twoGb))
        assertTrue(s.allocations.isEmpty())
    }

    @Test fun `no allocation when only checking`() {
        val s = FakeVoiceStorage(allocatable = 10 * gb)
        assertEquals(VoiceStorageGuard.Result.Enough, VoiceStorageGuard.check(s, dir, 1L, halfGb, allocate = false))
        assertTrue(s.allocations.isEmpty())
    }

    @Test fun `a throwing StorageManager falls back to usable space with the same margin, and the guard never throws`() {
        listOf(IOException("no volume"), SecurityException("denied"), IllegalArgumentException("bad uuid")).forEach { e ->
            val roomy = FakeVoiceStorage(askThrows = e, usable = 2 * gb)
            assertEquals(e.toString(), VoiceStorageGuard.Result.Enough, VoiceStorageGuard.check(roomy, dir, 64_000_000L, halfGb))
            val tight = FakeVoiceStorage(askThrows = e, usable = 400_000_000L)
            assertEquals(VoiceStorageGuard.Result.Short(164_000_000L), VoiceStorageGuard.check(tight, dir, 64_000_000L, halfGb))
        }
        // allocateBytes refusing (IOException: can't free that much) also falls back
        val refused = FakeVoiceStorage(allocatable = 10 * gb, allocateThrows = IOException("ENOSPC"), usable = 100_000_000L)
        assertTrue(VoiceStorageGuard.check(refused, dir, 64_000_000L, halfGb) is VoiceStorageGuard.Result.Short)
        // everything throws: can't tell, so it refuses rather than risk filling the phone (and doesn't throw)
        val broken =
            FakeVoiceStorage(
                askThrows = SecurityException(),
                usableThrows = SecurityException(),
                totalThrows = SecurityException(),
            )
        assertEquals(VoiceStorageGuard.Result.Short(564_000_000L), VoiceStorageGuard.check(broken, dir, 64_000_000L, halfGb))
        // total unknown: the margin rule is asked for a 0-byte volume (its minimum)
        val seen = mutableListOf<Long>()
        val noTotal = FakeVoiceStorage(allocatable = 500_000_000L, totalThrows = IOException())
        val recording: (Long) -> Long = { total ->
            seen += total
            500_000_000L
        }
        val result = VoiceStorageGuard.check(noTotal, dir, 64_000_000L, marginBytes = recording)
        assertEquals(VoiceStorageGuard.Result.Short(64_000_000L), result)
        assertEquals(listOf(0L), seen)
    }

    @Test fun `a margin rule that throws refuses the download and allocates nothing`() {
        val s = FakeVoiceStorage(allocatable = 10 * gb, total = 64 * gb)
        val result = VoiceStorageGuard.check(s, dir, 64_000_000L, marginBytes = { throw IllegalStateException("no rule") })
        assertEquals(VoiceStorageGuard.Result.Short(64_000_000L), result)
        assertTrue(s.allocations.isEmpty())
    }
}
