package com.kokannadian.companion.app.licensing

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.ExpiryReason
import com.kokannadian.companion.licensing.TrialEntitlementRepository
import com.kokannadian.companion.licensing.TrialLimits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class SendGateTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `a message during the trial is counted once and sent`() =
        runTest {
            val repo = RecordingEntitlements(Entitlement.Trial(Duration.ofDays(2), messagesRemaining = 10))
            assertEquals(SendGate.Decision.SEND, SendGate(repo).admit())
            assertEquals(listOf("recordMessage"), repo.calls)
        }

    @Test
    fun `expired trial opens the paywall and counts nothing`() =
        runTest {
            for (reason in ExpiryReason.entries) {
                val repo = RecordingEntitlements(Entitlement.Expired(reason))
                assertEquals(SendGate.Decision.PAYWALL, SendGate(repo).admit())
                assertEquals(0, repo.messages)
            }
        }

    @Test
    fun `unlocked always sends`() =
        runTest {
            val repo = RecordingEntitlements(Entitlement.Unlocked)
            repeat(100) { assertEquals(SendGate.Decision.SEND, SendGate(repo).admit()) }
        }

    @Test
    fun `with the real trial store, message 50 is sent and message 51 hits the paywall`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = SupervisorJob()
            val file = tmp.root.resolve("licensing.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(coroutineContext + job)) { file }
            val repo = TrialEntitlementRepository(store, TestClock(), TrialLimits(Duration.ofDays(3), 50))
            val gate = SendGate(repo)
            repo.checkpoint()

            repeat(49) { assertEquals(SendGate.Decision.SEND, gate.admit()) }
            assertEquals(Entitlement.Trial(Duration.ofDays(3), messagesRemaining = 1), repo.entitlement.first())
            assertEquals(SendGate.Decision.SEND, gate.admit()) // the 50th
            assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), repo.entitlement.first())
            assertEquals(SendGate.Decision.PAYWALL, gate.admit()) // 51st: blocked, not counted
            assertEquals(SendGate.Decision.PAYWALL, gate.admit())
            assertEquals(Entitlement.Expired(ExpiryReason.MESSAGES_USED), repo.entitlement.first())

            repo.setUnlocked(true) // after a purchase
            assertEquals(SendGate.Decision.SEND, gate.admit())
            job.cancelAndJoin()
        }
}
