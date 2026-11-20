package com.kokannadian.companion.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.chat.llm.StorageCheck
import com.kokannadian.companion.voice.android.PiperVoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Piper voice downloads keep the model download's free-space margin: [CompanionApplication] hands :voice chat's
 * [StorageCheck.marginBytes] (:voice doesn't depend on :chat, so the rule isn't copied there).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PiperMarginWiringTest {
    @Test fun theAppGivesPiperVoicesStorageCheckMarginBytes() {
        val app: Application = ApplicationProvider.getApplicationContext()
        assertTrue(app is CompanionApplication)
        val margin = PiperVoices.marginBytes
        assertNotNull("set in CompanionApplication.onCreate", margin)
        val gb = 1_000_000_000L
        listOf(0L, 4 * gb, 12 * gb, 20 * gb, 64 * gb, 128 * gb, 512 * gb).forEach { total ->
            assertEquals("volume $total", StorageCheck.marginBytes(total), margin!!(total))
        }
        assertEquals(2 * gb, margin!!(128 * gb)) // 10% of a 128 GB phone, capped at 2 GB
        val source = File("src/main/kotlin/com/kokannadian/companion/app/CompanionApplication.kt").readText()
        assertTrue(source.contains("PiperVoices.marginBytes = StorageCheck::marginBytes"))
    }
}
