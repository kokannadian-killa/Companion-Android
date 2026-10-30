package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.platform.AppEntry
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * The whole "download what the task needs" flow with the real :actions tools and the real ChatController:
 * open_app / set_alarm hit a missing app -> get_app card (ASKING) -> Allow opens the Play Store page -> the app is
 * installed -> back in the app Maya offers to finish with a NEW card; nothing runs without that fresh Allow.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GetAppChatFlowTest {
    private class Session(
        val g: TestGraph,
        val registry: ToolRegistry,
        val chat: ChatController,
        val auto: InMemoryAutoApproveStore,
    )

    private fun TestScope.session(g: TestGraph = TestGraph(catalog = FakeCatalog(apps = emptyList()))): Session {
        val clock = { testScheduler.currentTime }
        val auto = InMemoryAutoApproveStore()
        val registry = ToolRegistry(g.graph.tools, clock = clock, autoApprove = auto, expiryScope = backgroundScope)
        val chat =
            ChatController(
                tools = registry,
                parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
                systemPrompt = "test persona",
                streamChunkDelayMs = 0,
                reactionMs = 0,
                clock = clock,
                expiryScope = backgroundScope,
            )
        return Session(g, registry, chat, auto)
    }

    private fun ChatController.card() = state.value.pending as? PendingAction.Confirm

    /** What ChatSession.offerPendingResume does on onResume. */
    private suspend fun Session.comeBack(): Boolean {
        val p = g.graph.appResume.ready() ?: return false
        val shown = chat.offerResume(p.tool, p.argsJson, p.appName)
        if (shown) g.graph.appResume.clear()
        return shown
    }

    @Test fun openMissingAppAsksToGetItWithTheAskingPose() =
        runTest {
            val s = session()
            val reply = s.chat.send("open Spotify")
            runCurrent()
            assertEquals("I need Spotify for that. Open its Play Store page? Tap Allow.", reply)
            val card = s.chat.card()!!
            assertEquals(ToolNames.GET_APP, card.toolName)
            assertEquals(AvatarState.ASKING, s.chat.state.value.avatar)
            assertEquals(
                listOf(ToolNames.GET_APP),
                s.registry.pendingRequests.value
                    .map(ApprovalRequest::tool),
            )
            assertTrue(
                "nothing opened before Allow",
                s.g.launcher.launched
                    .isEmpty(),
            )
        }

    @Test fun notNowOpensNothingAndRemembersNothing() =
        runTest {
            val s = session()
            s.chat.send("open Spotify")
            s.chat.respondToConfirmation(false)
            runCurrent()
            assertTrue(
                s.g.launcher.launched
                    .isEmpty(),
            )
            assertNull(
                s.g.graph.pendingResume
                    .get(),
            )
            assertFalse(s.comeBack())
        }

    @Test fun allowOpensStoreThenResumeNeedsAFreshAllow() =
        runTest {
            val s = session()
            s.chat.send("open Spotify")
            s.chat.respondToConfirmation(true)
            runCurrent()
            assertEquals(
                "market://details?id=com.spotify.music",
                s.g.launcher.launched
                    .single()
                    .data,
            )
            assertNotNull(
                s.g.graph.pendingResume
                    .get(),
            )

            // Back in the app before it's installed: no offer, still remembered.
            assertFalse(s.comeBack())
            assertNull(s.chat.card())

            // Installed. Even with "don't ask again" on for open_app, the resume is a new card and nothing runs yet.
            assertTrue(s.registry.setAutoApprove(ToolNames.OPEN_APP, true))
            s.g.catalog.apps = listOf(AppEntry("Spotify", "com.spotify.music"))
            assertTrue(s.comeBack())
            runCurrent()
            val card = s.chat.card()!!
            assertEquals(ToolNames.OPEN_APP, card.toolName)
            assertEquals("Spotify is installed now. Want me to open Spotify? Tap Allow.", card.prompt)
            assertEquals(AvatarState.ASKING, s.chat.state.value.avatar)
            assertTrue(
                "never auto-run",
                s.g.catalog.launched
                    .isEmpty(),
            )
            assertNull(
                "offered once: cleared",
                s.g.graph.pendingResume
                    .get(),
            )
            assertFalse("no second offer", s.comeBack())

            s.chat.respondToConfirmation(true)
            runCurrent()
            assertEquals(listOf("com.spotify.music"), s.g.catalog.launched)
        }

    @Test fun resumeDeniedRunsNothing() =
        runTest {
            val s = session()
            s.chat.send("open Spotify")
            s.chat.respondToConfirmation(true)
            s.g.catalog.apps = listOf(AppEntry("Spotify", "com.spotify.music"))
            assertTrue(s.comeBack())
            s.chat.respondToConfirmation(false)
            runCurrent()
            assertTrue(
                s.g.catalog.launched
                    .isEmpty(),
            )
            assertNull(
                s.g.graph.pendingResume
                    .get(),
            )
        }

    @Test fun resumeCardExpiresLikeAnyCardAndRunsNothing() =
        runTest {
            val s = session()
            s.chat.send("open Spotify")
            s.chat.respondToConfirmation(true)
            s.g.catalog.apps = listOf(AppEntry("Spotify", "com.spotify.music"))
            assertTrue(s.comeBack())
            advanceTimeBy(ApprovalRequest.TTL_MILLIS + 1)
            runCurrent()
            assertNull(s.chat.card())
            assertTrue(
                s.registry.pendingRequests.value
                    .isEmpty(),
            )
            assertTrue(
                s.g.catalog.launched
                    .isEmpty(),
            )
        }

    @Test fun resumeIsNotOfferedOverAnotherCard() =
        runTest {
            val s = session()
            s.chat.send("open Spotify")
            s.chat.respondToConfirmation(true)
            s.g.catalog.apps = listOf(AppEntry("Spotify", "com.spotify.music"))
            s.chat.send("take a note: buy oat milk") // a different card is up
            assertEquals(ToolNames.CREATE_NOTE, s.chat.card()!!.toolName)
            assertFalse(s.comeBack())
            assertNotNull(
                "kept for later",
                s.g.graph.pendingResume
                    .get(),
            )
        }

    @Test fun alarmWithNoClockAppOffersClockThenResumesTheAlarm() =
        runTest {
            var clockInstalled = false
            val g =
                TestGraph(
                    launcher =
                        FakeLauncher {
                            if (it.action == "android.intent.action.SET_ALARM" && !clockInstalled) {
                                LaunchOutcome.NO_HANDLER
                            } else {
                                LaunchOutcome.LAUNCHED
                            }
                        },
                    catalog = FakeCatalog(apps = emptyList()),
                )
            val s = session(g)
            s.chat.send("wake me up at 6:45")
            s.chat.respondToConfirmation(true) // allow the alarm: no clock app -> get_app card
            runCurrent()
            assertEquals(ToolNames.GET_APP, s.chat.card()!!.toolName)
            assertEquals("I need Clock for that. Open its Play Store page? Tap Allow.", s.chat.card()!!.prompt)
            s.chat.respondToConfirmation(true)
            assertEquals(
                "market://details?id=com.google.android.deskclock",
                g.launcher.launched
                    .single()
                    .data,
            )

            clockInstalled = true
            g.catalog.apps = listOf(AppEntry("Clock", "com.google.android.deskclock"))
            assertTrue(s.comeBack())
            assertEquals(ToolNames.SET_ALARM, s.chat.card()!!.toolName)
            assertEquals(1, g.launcher.launched.size) // still only the store page
            s.chat.respondToConfirmation(true)
            assertEquals(
                "android.intent.action.SET_ALARM",
                g.launcher.launched
                    .last()
                    .action,
            )
        }
}
