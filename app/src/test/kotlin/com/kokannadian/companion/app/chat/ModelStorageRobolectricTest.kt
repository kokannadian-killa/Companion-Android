package com.kokannadian.companion.app.chat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.chat.llm.StorageCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowStatFs
import java.io.IOException

/** [ModelStorage]: StorageManager.allocateBytes before the model download, and the volume size for the margin. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class ModelStorageRobolectricTest {
    @get:Rule val tmp = TemporaryFolder()

    private val needed = 1_617_320_736L

    @Test fun aGrantedAllocationLeavesNothingShortAndAsksForExactlyWhatIsNeeded() {
        val asked = mutableListOf<Long>()
        assertEquals(0L, ModelStorage.reserve(needed, allocate = { asked += it }, available = { 0L }))
        assertEquals(listOf(needed), asked)
    }

    @Test fun anAllocationTheSystemRefusesReportsWhatIsStillShort() {
        val short = ModelStorage.reserve(needed, allocate = { throw IOException("full") }, available = { 1_000_000_000L })
        assertEquals(needed - 1_000_000_000L, short)
    }

    @Test fun anyOtherAllocationErrorStillShowsTheFreeSpaceCard() {
        assertEquals(1L, ModelStorage.reserve(needed, allocate = { throw SecurityException("no") }, available = { needed * 2 }))
        assertEquals(1L, ModelStorage.reserve(needed, allocate = { throw IllegalArgumentException("uuid") }, available = { needed }))
        // free space unreadable too: the whole amount is short
        assertEquals(
            needed,
            ModelStorage.reserve(needed, allocate = { throw IOException("full") }, available = { throw IllegalStateException() }),
        )
    }

    @Test fun theVolumeSizeComesFromStatFs() {
        val dir = tmp.newFolder("models")
        ShadowStatFs.registerStats(dir, 32_000_000, 1_000_000, 1_000_000) // 4 KiB blocks
        assertEquals(32_000_000L * 4096, ModelStorage.volumeBytes(dir))
    }

    @Test fun theMarginForARealVolumeIsCappedAt2Gb() {
        val gb = 1_000_000_000L
        val cases = listOf(4 * gb to 500_000_000L, 8 * gb to 800_000_000L, 32 * gb to 2 * gb, 128 * gb to 2 * gb, 512 * gb to 2 * gb)
        for ((volume, margin) in cases) {
            val dir = tmp.newFolder("v$volume")
            ShadowStatFs.registerStats(dir, (volume / 4096).toInt(), 0, 0)
            assertEquals("volume $volume", margin, StorageCheck.marginBytes(ModelStorage.volumeBytes(dir)))
        }
    }

    @Test fun thePlatformCallsNeverThrow() {
        val app: Context = ApplicationProvider.getApplicationContext()
        val dir = tmp.newFolder("models")
        ShadowStatFs.registerStats(dir, 1_000_000, 500_000, 500_000)
        assertTrue(ModelStorage.reserve(app, dir, needed) >= 0L)
        assertTrue(ModelStorage.allocatableBytes(app, dir) >= 0L)
    }
}
