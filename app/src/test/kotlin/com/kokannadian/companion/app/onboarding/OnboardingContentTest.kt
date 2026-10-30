package com.kokannadian.companion.app.onboarding

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingContentTest {
    @Test fun fourPagesInOrder() =
        assertEquals(
            listOf(OnboardingPage.Hello, OnboardingPage.Abilities, OnboardingPage.Privacy, OnboardingPage.Permissions),
            OnboardingPage.all,
        )

    @Test fun helloWaves() = assertEquals(AvatarState.WAVE, OnboardingPage.Hello.pose)

    @Test fun placeholderNameIsCompanion() {
        assertEquals("Companion", APP_NAME)
        assertTrue(OnboardingPage.Hello.title.contains("Companion"))
    }

    @Test fun abilitiesCoverAllSixTools() {
        val labels = OnboardingPage.Abilities.capabilities.joinToString(" ") { it.label.lowercase() }
        listOf("reminder", "alarm", "timer", "calendar", "note", "apps").forEach { assertTrue("missing $it", it in labels) }
    }

    @Test fun permissionsExplainEachGroupOnce() =
        assertEquals(
            CompanionPermission.entries.toSet(),
            OnboardingPage.Permissions.explainers
                .map { it.permission }
                .toSet(),
        )

    @Test fun stubNeverClaimsAGrant() =
        runBlocking {
            val stub = StubPermissionRequester()
            CompanionPermission.entries.forEach {
                assertEquals(PermissionStatus.UNKNOWN, stub.status(it))
                assertEquals(PermissionStatus.UNKNOWN, stub.request(it))
            }
        }
}
