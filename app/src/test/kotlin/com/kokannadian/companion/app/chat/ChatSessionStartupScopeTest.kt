package com.kokannadian.companion.app.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Collections

/**
 * ChatSession's startup scope ([ChatSession.startupScope], used for its diskScope): a throw in a startup job (settings
 * flow, PersonaPrompt.load, CompanionNameMirror.write, model.start) is handled and degrades instead of killing the app.
 */
class ChatSessionStartupScopeTest {
    private val failures: MutableList<Throwable> = Collections.synchronizedList(mutableListOf())
    private val uncaught: MutableList<Throwable> = Collections.synchronizedList(mutableListOf())
    private var previous: Thread.UncaughtExceptionHandler? = null

    @Before fun watchUncaught() {
        previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, t -> uncaught += t }
    }

    @After fun restoreUncaught() {
        Thread.setDefaultUncaughtExceptionHandler(previous)
    }

    private fun waitFor(condition: () -> Boolean) = runBlocking { withTimeout(5_000) { while (!condition()) kotlinx.coroutines.delay(10) } }

    @Test fun `a throwing persona load is handled, not crashed on, and the other startup jobs keep running`() {
        val scope = ChatSession.startupScope(Dispatchers.IO) { failures += it }
        val siblingDone = CompletableDeferred<Unit>()
        val failed = scope.launch { throw IllegalStateException("persona asset missing") }
        scope.launch { siblingDone.complete(Unit) }
        runBlocking {
            withTimeout(5_000) {
                failed.join()
                siblingDone.await()
            }
        }
        waitFor { failures.isNotEmpty() }
        assertTrue("SupervisorJob kept: the scope survives a failed child", scope.isActive)
        assertTrue(uncaught.isEmpty())
        assertEquals(1, failures.size)
        assertTrue(failures.single() is IllegalStateException)
        // Later startup work can still be launched.
        val later = scope.launch { }
        runBlocking { later.join() }
        assertFalse(later.isCancelled)
        scope.cancel()
    }

    @Test fun `a throwing fake model start (native Error) is handled, not crashed on`() {
        val scope = ChatSession.startupScope(Dispatchers.IO) { failures += it }
        val fakeModelStart: suspend () -> Unit = { throw UnsatisfiedLinkError("dlopen failed") }
        runBlocking { scope.launch { fakeModelStart() }.join() }
        waitFor { failures.isNotEmpty() }
        assertTrue(uncaught.isEmpty())
        assertTrue(failures.single() is UnsatisfiedLinkError)
        assertTrue(scope.isActive)
        scope.cancel()
    }

    @Test fun `a settings flow that throws leaves the stateIn default in place`() {
        val scope = ChatSession.startupScope(Dispatchers.IO) { failures += it }
        val broken = flow<String> { throw java.io.IOException("datastore unreadable") }
        val name = broken.stateIn(scope, SharingStarted.Eagerly, "Maya")
        waitFor { failures.isNotEmpty() }
        assertEquals("Maya", name.value)
        assertTrue(uncaught.isEmpty())
        assertTrue(scope.isActive)
        scope.cancel()
    }

    @Test fun `cancellation still propagates and never reaches the failure handler`() {
        val scope = ChatSession.startupScope(Dispatchers.IO) { failures += it }
        val selfCancelled = scope.launch { throw CancellationException("stop") }
        val started = CompletableDeferred<Unit>()
        val waiting =
            scope.launch {
                started.complete(Unit)
                awaitCancellation()
            }
        runBlocking {
            selfCancelled.join()
            started.await()
        }
        assertTrue(selfCancelled.isCancelled)
        assertTrue("a cancelled child doesn't cancel the scope", scope.isActive)
        scope.cancel()
        runBlocking { withTimeout(5_000) { scope.coroutineContext.job.join() } }
        assertTrue(waiting.isCancelled)
        assertTrue("cancellation is not a failure", failures.isEmpty())
        assertTrue(uncaught.isEmpty())
    }

    @Test fun `ChatSession runs its startup jobs on the hardened scope`() {
        val src =
            listOf("src/main/kotlin", "app/src/main/kotlin")
                .map { File(it, "com/kokannadian/companion/app/chat/ChatSession.kt") }
                .first { it.exists() }
                .readText()
        assertTrue(src.contains("private val diskScope = startupScope(Dispatchers.IO)"))
        assertFalse(src.contains("CoroutineScope(SupervisorJob() + Dispatchers.IO)"))
        // The main-thread session scope has the same silent handler.
        assertTrue(src.contains("val scope = startupScope(Dispatchers.Main.immediate)"))
        val jobs =
            listOf(
                "CompanionNameMirror.write(app, it)",
                "model.start()",
                "settings.migrateLegacyName()",
                "combine(settings.active, adultStatus) { a, adult -> a to adult }.collectEach",
            )
        for (job in jobs) {
            val at = src.indexOf(job)
            assertTrue(job, at > 0)
            assertTrue("$job runs in diskScope", src.lastIndexOf("diskScope.launch", at) > src.indexOf("init {"))
        }
    }
}
