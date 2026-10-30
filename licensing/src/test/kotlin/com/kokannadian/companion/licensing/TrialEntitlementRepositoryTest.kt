package com.kokannadian.companion.licensing

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
class TrialEntitlementRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val day = Duration.ofDays(1).toMillis()
    private val clock = FakeTrialClock()

    private fun CoroutineScope.repository(scopeJob: Job): TrialEntitlementRepository {
        val file = tmp.root.resolve("licensing.preferences_pb")
        val store =
            PreferenceDataStoreFactory.create(scope = CoroutineScope(coroutineContext + scopeJob)) { file }
        return TrialEntitlementRepository(store, clock, TrialLimits(Duration.ofDays(3), 50))
    }

    @Test
    fun `state survives a reload of the DataStore`() =
        runTest(UnconfinedTestDispatcher()) {
            val job1 = SupervisorJob()
            val first = repository(job1)
            first.checkpoint()
            repeat(20) { first.recordMessage() }
            clock.pass(day)
            first.checkpoint()
            job1.cancelAndJoin() // close the first DataStore (one active instance per file)

            clock.pass(day)
            val job2 = SupervisorJob()
            val reloaded = repository(job2)
            assertEquals(
                Entitlement.Trial(timeRemaining = Duration.ofDays(1), messagesRemaining = 30),
                reloaded.entitlement.first(),
            )
            job2.cancelAndJoin()
        }

    @Test
    fun `messages recorded through the repository expire the trial`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = SupervisorJob()
            val repo = repository(job)
            repeat(50) { repo.recordMessage() }
            assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), repo.entitlement.first())
            job.cancelAndJoin()
        }

    @Test
    fun `unlock overrides the trial and persists`() =
        runTest(UnconfinedTestDispatcher()) {
            val job1 = SupervisorJob()
            val repo = repository(job1)
            repeat(50) { repo.recordMessage() }
            repo.setUnlocked(true)
            assertEquals(Entitlement.Unlocked, repo.entitlement.first())
            job1.cancelAndJoin()

            val job2 = SupervisorJob()
            val reloaded = repository(job2)
            assertEquals(Entitlement.Unlocked, reloaded.entitlement.first())
            reloaded.setUnlocked(false) // e.g. refunded
            assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), reloaded.entitlement.first())
            job2.cancelAndJoin()
        }

    @Test
    fun `license checker maps entitlement`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = SupervisorJob()
            val repo = repository(job)
            val checker = EntitlementLicenseChecker(repo)
            assertEquals(com.kokannadian.companion.core.licensing.LicenseState.Licensed, checker.check())
            repeat(50) { repo.recordMessage() }
            assertEquals(com.kokannadian.companion.core.licensing.LicenseState.NotLicensed, checker.check())
            job.cancelAndJoin()
        }
}
