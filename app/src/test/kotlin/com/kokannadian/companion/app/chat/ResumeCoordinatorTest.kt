package com.kokannadian.companion.app.chat

import com.kokannadian.companion.actions.ResumeOffer
import com.kokannadian.companion.app.chat.ResumeCoordinator.Result
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Who offers get_app's resume, when, and only once (chat card vs overlay hint). */
@OptIn(ExperimentalCoroutinesApi::class)
class ResumeCoordinatorTest {
    private class Env {
        var entry: ResumeOffer? = ResumeOffer("open_app", """{"app_name":"Spotify"}""", "Spotify", 1_000L)
        var chat = false
        var overlay = true
        var busy = false
        var cardAccepted = true
        val cards = mutableListOf<ResumeOffer>()
        var gate: CompletableDeferred<Unit>? = null

        val c =
            ResumeCoordinator(
                ready = {
                    gate?.await()
                    entry
                },
                clear = { shown -> if (entry == shown) entry = null },
                showCard = {
                    if (cardAccepted) cards += it
                    cardAccepted
                },
                busy = { busy },
                chatVisible = { chat },
                overlayVisible = { overlay },
            )
    }

    @Test fun chatInFrontGetsAFreshCardAndTheEntryIsCleared() =
        runTest {
            val e = Env().apply { chat = true }
            assertEquals(Result.CARD, e.c.check())
            assertEquals(1, e.cards.size)
            assertNull(e.entry)
            assertNull(e.c.hint.value)
            assertEquals(Result.NONE, e.c.check()) // nothing left: never twice
            assertEquals(1, e.cards.size)
        }

    @Test fun overlayOnlyGetsAHintAndNoCard() =
        runTest {
            val e = Env()
            assertEquals(Result.HINT, e.c.check())
            assertEquals(ResumeCoordinator.Hint("Spotify", 1_000L), e.c.hint.value)
            assertTrue("no card until tapped", e.cards.isEmpty())
            assertTrue("entry kept", e.entry != null)
        }

    @Test fun hintIsShownOncePerEntry() =
        runTest {
            val e = Env()
            e.c.check()
            e.c.dismissHint() // bubble timed out
            assertEquals(Result.NONE, e.c.check())
            assertNull(e.c.hint.value)
            // A new entry (another get_app later) can be hinted again.
            e.entry = e.entry!!.copy(savedAtEpochMillis = 2_000L)
            assertEquals(Result.HINT, e.c.check())
        }

    @Test fun tapOnTheHintAsksForAFreshCard() =
        runTest {
            val e = Env()
            e.c.check()
            assertTrue(e.c.accept())
            assertEquals(1, e.cards.size)
            assertNull(e.entry)
            assertNull(e.c.hint.value)
            assertFalse("a second tap does nothing", e.c.accept())
            assertEquals(1, e.cards.size)
        }

    @Test fun acceptWithoutAHintDoesNothing() =
        runTest {
            val e = Env()
            assertFalse(e.c.accept())
            assertTrue(e.cards.isEmpty())
        }

    @Test fun expiredEntryOffersNothingAndDropsTheHint() =
        runTest {
            val e = Env()
            e.c.check()
            e.entry = null // ready() returns null after 30 minutes (and clears it)
            assertFalse(e.c.accept())
            assertTrue(e.cards.isEmpty())
            assertNull(e.c.hint.value)
            assertEquals(Result.NONE, e.c.check())
        }

    @Test fun neverOverAPendingCardOrAStreamingReply() =
        runTest {
            val e = Env().apply { busy = true }
            assertEquals(Result.BUSY, e.c.check())
            e.chat = true
            assertEquals(Result.BUSY, e.c.check())
            assertTrue(e.cards.isEmpty())
            assertTrue("kept for later", e.entry != null)
            e.busy = false
            e.chat = false
            e.c.check()
            e.busy = true
            assertFalse("tap while a card is up opens that card instead", e.c.accept())
            assertTrue(e.cards.isEmpty())
        }

    @Test fun refusedCardKeepsTheEntry() =
        runTest {
            val e =
                Env().apply {
                    chat = true
                    cardAccepted = false
                }
            assertEquals(Result.NONE, e.c.check())
            assertTrue(e.entry != null)
        }

    @Test fun chatAndOverlayTriggeringTogetherShowOneOffer() =
        runTest {
            val e =
                Env().apply {
                    chat = true
                    gate = CompletableDeferred()
                }
            val a = async { e.c.check() } // e.g. ProcessLifecycleOwner ON_START
            val b = async { e.c.check() } // and the chat's onResume, at the same time
            runCurrent()
            e.gate!!.complete(Unit)
            val results = listOf(a.await(), b.await())
            assertEquals(listOf(Result.CARD, Result.NONE), results.sortedBy { it != Result.CARD })
            assertEquals(1, e.cards.size)
        }

    @Test fun nothingWhenNeitherSurfaceIsShowing() =
        runTest {
            val e = Env().apply { overlay = false }
            assertEquals(Result.NONE, e.c.check())
            assertNull(e.c.hint.value)
            assertTrue(e.entry != null)
        }

    @Test fun aNewerRequestRememberedWhileTheCardShowsIsKept() =
        runTest {
            val newer = ResumeOffer("set_alarm", """{"time":"07:00"}""", "Clock", 2_000L)
            val e = Env().apply { chat = true }
            val c =
                ResumeCoordinator(
                    ready = { e.entry },
                    clear = { shown -> if (e.entry == shown) e.entry = null },
                    showCard = {
                        e.entry = newer // get_app remembered another request in the meantime
                        true
                    },
                    busy = { false },
                    chatVisible = { true },
                    overlayVisible = { false },
                )
            assertEquals(Result.CARD, c.check())
            assertEquals("the newer request is not lost", newer, e.entry)
        }
}
