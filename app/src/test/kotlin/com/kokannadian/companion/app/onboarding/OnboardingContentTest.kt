package com.kokannadian.companion.app.onboarding

import com.kokannadian.companion.app.permissions.PermissionCopy
import com.kokannadian.companion.app.permissions.stateText
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus
import com.kokannadian.companion.core.permissions.PermissionStatus.DENIED
import com.kokannadian.companion.core.permissions.PermissionStatus.GRANTED
import com.kokannadian.companion.core.permissions.PermissionStatus.NOT_REQUIRED
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingContentTest {
    // Roster gate: Maya is the only selectable companion, so there is no picker page (see the roster tests below).
    private val intro = listOf(OnboardingPage.Hello, OnboardingPage.Abilities, OnboardingPage.Privacy)

    // ---- which steps show, per API level ----

    @Test fun android14FreshInstallShowsBothSteps() =
        assertEquals(
            intro + OnboardingPage.Notifications + OnboardingPage.ExactAlarms,
            OnboardingPage.pagesFor(34, DENIED, DENIED),
        )

    @Test fun helloMentionsReporting() {
        assertTrue(OnboardingPage.Hello.bodyFor("App").endsWith("If Maya ever says something off, long-press the message to report it."))
        assertTrue(
            OnboardingPage.Hello.bodyFor("App", "Ava").endsWith("If Ava ever says something off, long-press the message to report it."),
        )
    }

    @Test fun android12HasNoNotificationStep() =
        assertEquals(intro + OnboardingPage.ExactAlarms, OnboardingPage.pagesFor(31, NOT_REQUIRED, DENIED))

    @Test fun android11AndOlderHaveNoSteps() = assertEquals(intro, OnboardingPage.pagesFor(30, NOT_REQUIRED, NOT_REQUIRED))

    @Test fun notificationsOffInSettingsShowTheStepBelow33Too() {
        // Below 33 the status is DENIED only when they're switched off in Settings (or the Reminders channel is blocked).
        assertEquals(intro + OnboardingPage.Notifications, OnboardingPage.pagesFor(26, DENIED, NOT_REQUIRED))
        assertEquals(intro + OnboardingPage.Notifications, OnboardingPage.pagesFor(30, DENIED, NOT_REQUIRED))
        assertEquals(intro + OnboardingPage.Notifications + OnboardingPage.ExactAlarms, OnboardingPage.pagesFor(31, DENIED, DENIED))
        assertEquals(intro + OnboardingPage.Notifications, OnboardingPage.pagesFor(33, DENIED, GRANTED))
    }

    @Test fun alreadyGrantedStepsAreSkipped() {
        assertEquals(intro + OnboardingPage.ExactAlarms, OnboardingPage.pagesFor(34, GRANTED, DENIED))
        assertEquals(intro + OnboardingPage.Notifications, OnboardingPage.pagesFor(34, DENIED, GRANTED))
        assertEquals(intro, OnboardingPage.pagesFor(35, GRANTED, GRANTED))
    }

    @Test fun overlayHookAppendsAfterThePermissionSteps() {
        val pages = OnboardingPage.pagesFor(34, DENIED, DENIED, extraSteps = listOf(OnboardingPage.Privacy))
        assertEquals(OnboardingPage.ExactAlarms, pages[pages.size - 2])
        assertEquals(OnboardingPage.Privacy, pages.last())
    }

    @Test fun stepsAskForTheRightPermission() {
        assertEquals(CompanionPermission.NOTIFICATIONS, OnboardingPage.Notifications.permission)
        assertEquals(CompanionPermission.EXACT_ALARMS, OnboardingPage.ExactAlarms.permission)
    }

    // ---- names: app name from @string/app_name, companion name from Settings ----

    // ---- roster, AI notice, flirting opt-in, Art's spots ----

    @Test fun pickingACompanionIsTheFirstPageWhenThereIsAChoice() {
        assertEquals(OnboardingPage.ChooseCompanion, OnboardingPage.pagesFor(34, DENIED, DENIED, selectableCompanions = 4).first())
        assertTrue(OnboardingPage.ChooseCompanion.body.contains("switch"))
    }

    @Test fun withOnlyMayaSelectableThereIsNoPickerPage() {
        assertEquals(1, com.kokannadian.companion.core.companion.CompanionRoster.selectable.size)
        val pages = OnboardingPage.pagesFor(34, DENIED, DENIED)
        assertFalse(OnboardingPage.ChooseCompanion in pages)
        assertEquals(OnboardingPage.Hello, pages.first())
        assertEquals(intro, OnboardingPage.introFor(1))
        assertEquals(listOf(OnboardingPage.ChooseCompanion) + intro, OnboardingPage.introFor(2))
    }

    @Test fun onboardingSaysOnceThatTheCompanionIsAnAi() {
        val pages = OnboardingPage.pagesFor(34, DENIED, DENIED)
        val mentions = pages.count { (it.title + it.body).contains(OnboardingPage.AI_NOTICE) }
        assertEquals(1, mentions)
        assertTrue(OnboardingPage.Hello.bodyFor("App", "Rowan").contains("I'm an AI companion, not a person."))
    }

    @Test fun flirtingIsMentionedAsAnOptInCappedAtPg13() {
        val b = OnboardingPage.ChooseCompanion.body
        assertTrue(b, b.contains("flirting") && b.contains("PG-13") && b.contains("Settings"))
    }

    @Test fun artsSpotsAreOnTheMatchingPages() {
        assertEquals(OnboardingSpot.WELCOME, OnboardingPage.Hello.spot)
        assertEquals(OnboardingSpot.REMINDERS, OnboardingPage.Abilities.spot)
        assertEquals(OnboardingSpot.ASK_FIRST, OnboardingPage.Privacy.spot)
        assertTrue(OnboardingPage.Privacy.body.contains("ask first"))
        assertEquals(null, OnboardingPage.ChooseCompanion.spot)
    }

    @Test fun onboardingCopyNeverGuiltTrips() {
        val bad = Regex("(?i)(don't leave|you'll miss|one more thing|only need me|lonely without|jealous)")
        OnboardingPage.pagesFor(34, DENIED, DENIED).forEach { assertFalse(it.body, bad.containsMatchIn(it.title + it.body)) }
    }

    @Test fun helloWaves() = assertEquals(AvatarState.WAVE, OnboardingPage.Hello.pose)

    @Test fun helloUsesTheCompanionsName() {
        assertEquals("Maya", COMPANION_DEFAULT_NAME)
        assertEquals("Hi, I'm Maya!", OnboardingPage.Hello.titleFor("Some App"))
        assertEquals("Hi, I'm Ava!", OnboardingPage.Hello.titleFor("Some App", "Ava"))
    }

    @Test fun appNameIsFilledInNeverHardcoded() {
        val pages = OnboardingPage.pagesFor(34, DENIED, DENIED)
        pages.forEach { p ->
            listOf(p.title, p.body).forEach { assertFalse("hardcoded app name in: $it", it.contains("Companion")) }
            assertFalse(p.bodyFor("Zed").contains(PermissionCopy.APP_TOKEN))
            assertFalse(p.titleFor("Zed").contains("{"))
        }
        assertTrue(OnboardingPage.ExactAlarms.bodyFor("Zed").contains("Zed"))
        assertTrue(OnboardingPage.Notifications.bodyFor("Zed").contains("Zed"))
    }

    // ---- copy ----

    @Test fun abilitiesCoverAllSixTools() {
        val labels = OnboardingPage.Abilities.capabilities.joinToString(" ") { it.label.lowercase() }
        listOf("reminder", "alarm", "timer", "calendar", "note", "apps").forEach { assertTrue("missing $it", it in labels) }
    }

    @Test fun calendarCopyNeverImpliesReadingIt() {
        assertEquals("So I can open your calendar with the event filled in for you to save", PermissionCopy.CALENDAR_WHY)
        val all =
            (OnboardingPage.Abilities.capabilities.map { it.label } + PermissionCopy.CALENDAR_WHY)
                .joinToString(" ")
                .lowercase()
        listOf("coming up", "check", "read", "see your").forEach { assertFalse("implies reading: $it", it in all) }
    }

    /** add_calendar_event opens the calendar app pre-filled; the user saves it. Never "add events". */
    @Test fun calendarCopySaysOpenFilledInNotAdd() {
        val label =
            OnboardingPage.Abilities.capabilities
                .single { "calendar" in it.label.lowercase() }
                .label
        assertEquals("Open your calendar with the event filled in", label)
        listOf(label, PermissionCopy.CALENDAR_WHY).forEach {
            assertFalse(it, Regex("""\badd(ed|s)?\b""", RegexOption.IGNORE_CASE).containsMatchIn(it))
            assertTrue(it, "filled in" in it)
        }
    }

    @Test fun lateWordingMatchesTheTool() {
        assertEquals(
            "may be up to about an hour late, or later while the phone is asleep",
            PermissionCopy.INEXACT_DELAY,
        )
        assertTrue(PermissionCopy.EXACT_SKIP_NOTE.contains("up to about an hour late"))
        assertTrue(PermissionCopy.EXACT_SKIP_NOTE.contains("while the phone is asleep"))
        assertEquals(
            "If you skip this, reminders still work, but they may be up to about an hour late, or later while the phone is asleep.",
            PermissionCopy.EXACT_SKIP_NOTE,
        )
        assertEquals(
            "Off: reminders may be up to about an hour late, or later while the phone is asleep",
            PermissionCopy.STATE_EXACT_OFF,
        )
        assertEquals(PermissionCopy.STATE_EXACT_OFF, stateText(CompanionPermission.EXACT_ALARMS, DENIED))
        assertEquals(PermissionCopy.STATE_NOTIF_OFF, stateText(CompanionPermission.NOTIFICATIONS, DENIED))
        assertEquals(PermissionCopy.STATE_NOT_NEEDED, stateText(CompanionPermission.EXACT_ALARMS, NOT_REQUIRED))
        assertEquals(PermissionCopy.STATE_ON, stateText(CompanionPermission.NOTIFICATIONS, GRANTED))
    }

    @Test fun stubNeverClaimsAGrant() =
        runBlocking {
            val stub = StubPermissionRequester()
            CompanionPermission.entries.forEach {
                assertEquals(PermissionStatus.UNKNOWN, stub.status(it))
                assertEquals(PermissionStatus.UNKNOWN, stub.request(it))
            }
        }
}
