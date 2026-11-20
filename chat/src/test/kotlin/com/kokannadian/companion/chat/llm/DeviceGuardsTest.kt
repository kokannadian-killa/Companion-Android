package com.kokannadian.companion.chat.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Locale

/** The pure free-space check, the RAM guard's thresholds, and the crash-safe loading marker (QA follow-ups to #126). */
class DeviceGuardsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val spec = ModelCatalog.DEFAULT
    private val gib = 1024L * 1024 * 1024

    @Test fun `the pinned model is the size the thresholds were worked out for`() {
        assertEquals(1_117_320_736L, spec.sizeBytes)
    }

    @Test fun `free space must cover what is left to download plus about 200 MB`() {
        assertEquals(spec.sizeBytes + 200_000_000L, StorageCheck.neededBytes(spec, partBytes = 0))
        assertEquals(200_000_000L + 117_320_736L, StorageCheck.neededBytes(spec, partBytes = 1_000_000_000L))
        // a bogus part bigger than the model counts as nothing left, never negative
        assertEquals(200_000_000L, StorageCheck.neededBytes(spec, partBytes = spec.sizeBytes * 2))
        assertEquals(0L, StorageCheck.shortBytes(spec, 0, availableBytes = spec.sizeBytes + 200_000_000L))
        assertEquals(1L, StorageCheck.shortBytes(spec, 0, availableBytes = spec.sizeBytes + 199_999_999L))
        assertEquals(spec.sizeBytes + 200_000_000L, StorageCheck.shortBytes(spec, 0, availableBytes = 0))
    }

    @Test fun `the free-up figure rounds up to a tenth of a GB in the phone's locale`() {
        assertEquals("1.4", StorageCheck.freeUpGbText(spec.sizeBytes + 200_000_000L, Locale.ENGLISH)) // 1.317 GB
        assertEquals("0.1", StorageCheck.freeUpGbText(1, Locale.ENGLISH))
        assertEquals("0.5", StorageCheck.freeUpGbText(500_000_000L, Locale.ENGLISH))
        assertEquals("0.6", StorageCheck.freeUpGbText(500_000_001L, Locale.ENGLISH))
        assertEquals("1,4", StorageCheck.freeUpGbText(spec.sizeBytes + 200_000_000L, Locale.FRENCH))
    }

    @Test fun `RAM guard - low-RAM devices and phones under 3 GiB can't run it`() {
        assertEquals(
            RamPolicy.Verdict.CantRun(CantRunReason.LOW_RAM_DEVICE),
            RamPolicy.assess(DeviceMemory(totalBytes = 8 * gib, availBytes = 4 * gib, isLowRamDevice = true)),
        )
        assertEquals(
            RamPolicy.Verdict.CantRun(CantRunReason.TOO_LITTLE_RAM),
            RamPolicy.assess(DeviceMemory(totalBytes = 2_900_000_000L, availBytes = 1_500_000_000L, isLowRamDevice = false)),
        )
        // a "4 GB" phone reports about 3.6 GiB and passes the total, with 2 GiB free (the small-phone floor)
        assertEquals(
            RamPolicy.Verdict.CanRun(4096),
            RamPolicy.assess(DeviceMemory(totalBytes = 3_870_000_000L, availBytes = 2 * gib, isLowRamDevice = false)),
        )
        assertEquals(
            RamPolicy.Verdict.CantRun(CantRunReason.LOW_MEMORY_NOW),
            RamPolicy.assess(DeviceMemory(totalBytes = 3_870_000_000L, availBytes = 1_300_000_000L, isLowRamDevice = false)),
        )
    }

    @Test fun `RAM guard - phones under 6 GiB need the larger of 2 GiB and 0_6 x model plus 0_5 GiB free, at 3, 4 and 6 GiB`() {
        val model = ModelCatalog.DEFAULT.sizeBytes
        val lowNow = RamPolicy.Verdict.CantRun(CantRunReason.LOW_MEMORY_NOW)
        // the shipped model's own floor is under 2 GiB, so 2 GiB is the floor for it
        assertTrue(RamPolicy.modelFloorBytes(model) < 2 * gib)
        for (total in listOf(3 * gib, 4 * gib, 6 * gib - 1)) {
            for (avail in listOf(gib, 3 * gib / 2, 2 * gib - 1)) {
                assertEquals("total $total avail $avail", lowNow, RamPolicy.assess(DeviceMemory(total, avail, false), model))
            }
            assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(DeviceMemory(total, 2 * gib, false), model))
            assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(DeviceMemory(total, 5 * gib / 2, false), model))
        }
        // 6 GiB and up: the 1 GiB floor as before, with the 3072 context below 2 GiB free
        for (total in listOf(6 * gib, 8 * gib)) {
            assertEquals(lowNow, RamPolicy.assess(DeviceMemory(total, gib - 1, false), model))
            assertEquals(RamPolicy.Verdict.CanRun(3072), RamPolicy.assess(DeviceMemory(total, gib, false), model))
            assertEquals(RamPolicy.Verdict.CanRun(3072), RamPolicy.assess(DeviceMemory(total, 3 * gib / 2, false), model))
            assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(DeviceMemory(total, 2 * gib, false), model))
        }
        // a bigger model raises the small-phone floor: 3 GiB of weights need 0.6 x 3 + 0.5 = 2.3 GiB free
        val big = 3 * gib
        val floor = RamPolicy.modelFloorBytes(big)
        assertEquals((3 * gib * 0.6).toLong() + gib / 2, floor)
        assertEquals(lowNow, RamPolicy.assess(DeviceMemory(4 * gib, floor - 1, false), big))
        assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(DeviceMemory(4 * gib, floor, false), big))
        assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(DeviceMemory(8 * gib, floor - 1, false), big))
        // unknown total (0) or unknown memory: no small-phone floor
        assertEquals(RamPolicy.Verdict.CanRun(3072), RamPolicy.assess(DeviceMemory(0, 3 * gib / 2, false), model))
        assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(null, model))
    }

    @Test fun `RAM guard - too little free right now is transient`() {
        val v = RamPolicy.assess(DeviceMemory(totalBytes = 8 * gib, availBytes = gib - 1, isLowRamDevice = false))
        assertEquals(RamPolicy.Verdict.CantRun(CantRunReason.LOW_MEMORY_NOW), v)
        assertEquals(true, CantRunReason.LOW_MEMORY_NOW.transient)
        assertEquals(false, CantRunReason.TOO_LITTLE_RAM.transient)
        assertEquals(
            RamPolicy.Verdict.CantRun(CantRunReason.LOW_MEMORY_NOW),
            RamPolicy.assess(DeviceMemory(8 * gib, 3 * gib, isLowRamDevice = false, lowMemoryNow = true)),
        )
    }

    @Test fun `context is 4096 with 2 GiB free, else the 3072 floor, never below what the prompt needs`() {
        assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(DeviceMemory(8 * gib, 2 * gib, false)))
        assertEquals(RamPolicy.Verdict.CanRun(3072), RamPolicy.assess(DeviceMemory(8 * gib, 2 * gib - 1, false)))
        assertEquals(RamPolicy.Verdict.CanRun(4096), RamPolicy.assess(null))
        assertEquals(true, RamPolicy.CONTEXT_FLOOR > 2048)
        assertEquals(true, ModelConfig("x").useMmap) // mmap stays on: the weights are file-backed pages
    }

    @Test fun `loading marker counts loads that never finished and survives a broken file`() {
        val dir = tmp.newFolder()
        val m = LoadMarker(dir)
        assertEquals(0, m.unfinished)
        m.begin()
        assertEquals(1, LoadMarker(dir).unfinished) // what the next process sees after a kill
        m.begin()
        assertEquals(2, LoadMarker(dir).unfinished)
        m.finished()
        assertEquals(0, LoadMarker(dir).unfinished)
        File(dir, LoadMarker.FILE_NAME).writeText("garbage")
        assertEquals(0, LoadMarker(dir).unfinished)
    }

    @Test fun `loading marker - a finished load clears it, and an app update starts the count again`() {
        val dir = tmp.newFolder()
        val v1 = LoadMarker(dir, appVersionCode = 41)
        v1.begin()
        v1.begin()
        assertEquals(2, LoadMarker(dir, appVersionCode = 41).unfinished) // same version: still can't run
        assertEquals(0, LoadMarker(dir, appVersionCode = 42).unfinished) // updated: the count is gone
        assertEquals(2, LoadMarker(dir, appVersionCode = 41).unfinished) // reading doesn't rewrite the file

        val v2 = LoadMarker(dir, appVersionCode = 42)
        v2.begin() // the update's first load counts from 0, not from the old 2
        assertEquals(1, LoadMarker(dir, appVersionCode = 42).unfinished)
        v2.finished()
        assertEquals(0, LoadMarker(dir, appVersionCode = 42).unfinished)

        File(dir, LoadMarker.FILE_NAME).writeText("2") // written by a build before the version was recorded
        assertEquals(0, LoadMarker(dir, appVersionCode = 42).unfinished)
        File(dir, LoadMarker.FILE_NAME).writeText("2@x")
        assertEquals(0, LoadMarker(dir, appVersionCode = 42).unfinished)
    }
}
