package com.kokannadian.companion.licensing

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Duration

/**
 * Startup hardening: a damaged or old licensing store must never crash the app, and must never read as a full unlock.
 * (The trial checkpoint runs on every ON_RESUME, so an exception here used to be a crash at launch in enforced builds.)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrialStoreHardeningTest {
    @get:Rule val tmp = TemporaryFolder()

    private val clock = FakeTrialClock()
    private val file by lazy { tmp.root.resolve("licensing.preferences_pb") }
    private val errors = mutableListOf<Throwable>()

    private fun CoroutineScope.repository(
        scopeJob: Job,
        handler: ReplaceFileCorruptionHandler<Preferences>? = TrialEntitlementRepository.corruptionHandler(),
    ): TrialEntitlementRepository {
        val store =
            PreferenceDataStoreFactory.create(corruptionHandler = handler, scope = CoroutineScope(coroutineContext + scopeJob)) { file }
        return TrialEntitlementRepository(store, clock, TrialLimits(Duration.ofDays(3), 50), onStoreError = { errors += it })
    }

    private fun corruptFile() = file.writeBytes(byteArrayOf(0x0a, 0x7f, 0x13, 0x37, 0x00, 0x42, 0x99.toByte()))

    @Test
    fun `corrupt store is replaced with an empty one, no crash, no unlock`() =
        runTest(UnconfinedTestDispatcher()) {
            corruptFile()
            val job = SupervisorJob()
            val repo = repository(job)
            repo.checkpoint() // used to throw CorruptionException out of the ON_RESUME coroutine
            repo.recordMessage()
            assertEquals(Entitlement.Trial(Duration.ofDays(3), 49), repo.entitlement.first())
            job.cancelAndJoin()
        }

    @Test
    fun `store errors on write are caught and reported, never thrown`() =
        runTest(UnconfinedTestDispatcher()) {
            corruptFile()
            val job = SupervisorJob()
            val repo = repository(job, handler = null) // no handler: every read and write fails with CorruptionException
            repo.checkpoint()
            repo.recordMessage()
            repo.setUnlocked(true)
            assertTrue(errors.isNotEmpty())
            assertTrue(errors.all { it is java.io.IOException })
            assertNotEquals(Entitlement.Unlocked, repo.entitlement.first()) // a failed write never grants the unlock
            job.cancelAndJoin()
        }

    @Test
    fun `values stored with an unexpected type read as absent and are rewritten`() =
        runTest(UnconfinedTestDispatcher()) {
            val job1 = SupervisorJob()
            val raw = PreferenceDataStoreFactory.create(scope = CoroutineScope(coroutineContext + job1)) { file }
            raw.edit {
                it[stringPreferencesKey("trial_start_wall_ms")] = "1700000000000"
                it[intPreferencesKey("trial_consumed_ms")] = 5
                it[longPreferencesKey("trial_messages_used")] = 7L
                it[stringPreferencesKey("full_unlock_owned")] = "true"
                it[stringPreferencesKey("full_unlock_verified_at_consumed_ms")] = "x"
                it[longPreferencesKey("trial_last_boot_count")] = 3L
            }
            job1.cancelAndJoin()

            val job2 = SupervisorJob()
            val repo = repository(job2)
            // Numbers of the other width are kept; strings are dropped; a non-boolean unlock flag is NOT an unlock.
            val before = repo.entitlement.first()
            assertTrue(before is Entitlement.Trial)
            assertEquals(43, (before as Entitlement.Trial).messagesRemaining)
            repo.checkpoint() // rewrites every key with its current type
            repo.recordMessage()
            assertEquals(42, (repo.entitlement.first() as Entitlement.Trial).messagesRemaining)
            assertTrue(errors.isEmpty())
            job2.cancelAndJoin()
        }
}
