package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.ExpiryReason
import com.kokannadian.companion.licensing.billing.BillingError
import com.kokannadian.companion.licensing.billing.OwnershipResult
import com.kokannadian.companion.licensing.billing.UnlockCoordinator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The resume sync runs on every ON_RESUME: a failing store or billing call must be logged, never crash the app. */
@OptIn(ExperimentalCoroutinesApi::class)
class LicensingScopeTest {
    @Test
    fun `an exception in a licensing job goes to onError and the scope keeps working`() =
        runTest {
            val errors = mutableListOf<Throwable>()
            val scope = Licensing.licensingScope(UnconfinedTestDispatcher(testScheduler)) { errors += it }
            scope.launch { throw IllegalStateException("billing client threw") }.join()
            var ranAfter = false
            scope.launch { ranAfter = true }.join()
            assertEquals(1, errors.size)
            assertTrue(errors.single() is IllegalStateException)
            assertTrue(ranAfter)
        }

    @Test
    fun `resume with the billing call throwing keeps the cached entitlement and does not crash`() =
        runTest {
            val errors = mutableListOf<Throwable>()
            val scope = Licensing.licensingScope(UnconfinedTestDispatcher(testScheduler)) { errors += it }
            val repo = RecordingEntitlements(Entitlement.Expired(ExpiryReason.TIME_UP))
            val throwing =
                object : com.kokannadian.companion.licensing.billing.BillingGateway by ScriptedGateway(OwnershipResult.NotOwned) {
                    override suspend fun queryFullUnlock(): OwnershipResult = throw SecurityException("store service refused")
                }
            scope.launch { ResumeSync(repo, UnlockCoordinator(throwing, repo)).run() }.join()
            assertEquals(listOf("checkpoint"), repo.calls) // no setUnlocked: nothing granted, nothing revoked
            assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), repo.entitlement.value)
            assertTrue(errors.single() is SecurityException)
        }

    @Test
    fun `resume with billing unavailable keeps the cached entitlement`() =
        runTest {
            val repo = RecordingEntitlements(Entitlement.Expired(ExpiryReason.TIME_UP))
            val gateway = ScriptedGateway(OwnershipResult.Failed(BillingError(BillingError.Kind.SERVICE_UNAVAILABLE, "offline")))
            ResumeSync(repo, UnlockCoordinator(gateway, repo)).run()
            assertEquals(listOf("checkpoint"), repo.calls)
            assertEquals(Entitlement.Expired(ExpiryReason.TIME_UP), repo.entitlement.value)
        }
}
