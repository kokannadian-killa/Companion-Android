package com.kokannadian.companion.licensing.android

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.ExpiryReason
import com.kokannadian.companion.licensing.FakeTrialClock
import com.kokannadian.companion.licensing.TrialEntitlementRepository
import com.kokannadian.companion.licensing.TrialLimits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration

/**
 * A damaged `licensing` file falls back to the fresh-install state ([TrialEntitlementRepository.corruptionHandler], the
 * handler licensingDataStore uses): the normal limited
 * trial, never an unlock and never unlimited; a store-confirmed purchase still unlocks.
 */
class TrialStoreCorruptionTest {
    @get:Rule val tmp = TemporaryFolder()

    private val garbage = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x0F, 0x7F, 0x00, 0x13)
    private val limits = TrialLimits(Duration.ofDays(3), 5)

    private fun <T> withRepo(
        file: File,
        handler: Boolean,
        block: suspend (TrialEntitlementRepository) -> T,
    ): T =
        runBlocking {
            val job = SupervisorJob()
            val store =
                PreferenceDataStoreFactory.create(
                    corruptionHandler = if (handler) TrialEntitlementRepository.corruptionHandler() else null,
                    scope = CoroutineScope(Dispatchers.IO + job),
                ) { file }
            try {
                block(TrialEntitlementRepository(store, FakeTrialClock(), limits))
            } finally {
                job.cancelAndJoin()
            }
        }

    private fun garbageFile() = tmp.newFile("licensing.preferences_pb").apply { writeBytes(garbage) }

    @Test fun `garbage bytes are really unreadable without the handler`() {
        val file = garbageFile()
        runBlocking {
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
            try {
                store.data.first()
                fail("expected CorruptionException")
            } catch (e: CorruptionException) {
                // the failure the handler is for
            } finally {
                job.cancelAndJoin()
            }
        }
    }

    @Test fun `a garbage file reads as a fresh install's trial with no throw`() {
        val fresh =
            withRepo(tmp.root.resolve("fresh.preferences_pb"), handler = true) { repo ->
                repo.checkpoint()
                repo.entitlement.first()
            }
        val afterCorruption =
            withRepo(garbageFile(), handler = true) { repo ->
                repo.checkpoint()
                repo.entitlement.first()
            }
        assertEquals(fresh, afterCorruption)
        assertEquals(Entitlement.Trial(Duration.ofDays(3), 5), afterCorruption)
        assertNotEquals(Entitlement.Unlocked, afterCorruption)
    }

    @Test fun `the reset trial is still limited, never unlimited`() {
        withRepo(garbageFile(), handler = true) { repo ->
            repo.checkpoint()
            repeat(5) { repo.recordMessage() }
            assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), repo.entitlement.first())
        }
    }

    @Test fun `a paying user's store-confirmed unlock still applies after a reset`() {
        withRepo(garbageFile(), handler = true) { repo ->
            repo.checkpoint()
            repo.setUnlocked(true) // UnlockCoordinator.restore() on start / resume
            assertEquals(Entitlement.Unlocked, repo.entitlement.first())
        }
    }
}
