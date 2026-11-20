package com.kokannadian.companion.app.startup

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.app.chat.ChatSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

/**
 * v0.0.1-be0577f closed on launch on a real phone. A throw anywhere in AppStartup.prepare used to escape
 * lifecycleScope.launch and kill the process on every launch. Now MainActivity shows StartupErrorScreen with the
 * real cause, and Try again runs startup again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class MainActivityStartupGuardTest {
    @get:Rule val compose = createEmptyComposeRule()

    @After
    fun reset() {
        AppStartup.sessionFactory = { ChatSession.get(it) }
    }

    @Test
    fun failingStartupShowsTheErrorScreenInsteadOfCrashing() {
        val calls = AtomicInteger()
        AppStartup.sessionFactory = {
            calls.incrementAndGet()
            throw IllegalStateException("boom from a test startup")
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntil(10_000) { compose.onAllNodesWithTagCount(StartupErrorTags.SCREEN) == 1 }
            scenario.onActivity { a ->
                assertFalse("activity must stay open", a.isFinishing)
                assertFalse(a.sessionUsable)
            }
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            // The real cause is on screen, not hidden.
            compose.onNodeWithTag(StartupErrorTags.DETAILS).assertExistsWithText("boom from a test startup")

            // Try again: startup runs again and, once it works, the app gets past the error screen.
            AppStartup.sessionFactory = { ChatSession.get(it) }
            compose.onNodeWithTag(StartupErrorTags.RETRY).performClick()
            compose.waitUntil(20_000) {
                var usable = false
                runCatching { scenario.onActivity { usable = it.sessionUsable } }
                usable
            }
            assertEquals(1, calls.get())
        }
    }

    @Test
    fun realStartupReachesTheAppOnAFreshInstall() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntil(20_000) {
                var usable = false
                scenario.onActivity { usable = it.sessionUsable }
                usable || compose.onAllNodesWithTagCount(StartupErrorTags.SCREEN) == 1
            }
            assertEquals("real startup must not end on the error screen", 0, compose.onAllNodesWithTagCount(StartupErrorTags.SCREEN))
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }

    @Test
    fun guardWrapsFailuresWithTheirStageAndKeepsTheCause() {
        val boom = IllegalArgumentException("bad prefs")
        val r = AppStartup.guard("prepare") { throw boom }
        val e = r.exceptionOrNull()
        assertTrue(e is StartupException)
        assertEquals("prepare", (e as StartupException).stage)
        assertSame(boom, e.cause)
        assertTrue(e.message!!.contains("IllegalArgumentException: bad prefs"))
    }

    @Test(expected = CancellationException::class)
    fun guardNeverSwallowsCancellation() {
        runBlocking { AppStartup.guard("prepare") { throw CancellationException("activity gone") } }
    }

    @Test
    fun detailsListTheVersionEveryCauseAndItsFrames() {
        val root = java.io.IOException("disk")
        val top = StartupException("prepare", IllegalStateException("wrapped", root))
        val text = startupErrorDetails(top, versionName = "0.0.1+test", sdkInt = 36, framesPerCause = 2)
        assertTrue(text, text.startsWith("Version 0.0.1+test · Android API 36\n"))
        assertTrue(text, text.contains(StartupException::class.java.name + ": Startup failed in prepare"))
        assertTrue(text, text.contains("Caused by: java.lang.IllegalStateException: wrapped"))
        assertTrue(text, text.contains("Caused by: java.io.IOException: disk"))
        assertTrue(text, text.contains("    at "))
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTagCount(tag: String): Int =
    onAllNodes(
        androidx.compose.ui.test
            .hasTestTag(tag),
    ).fetchSemanticsNodes().size

private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsWithText(part: String) {
    val node = fetchSemanticsNode()
    val text =
        node.config
            .getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }
            .joinToString { it.text }
    assertTrue("expected '$part' in: $text", text.contains(part))
}
