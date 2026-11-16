package com.kokannadian.companion.app.startup

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppStartupTest {
    @After
    fun resetFactory() {
        AppStartup.sessionFactory = { ChatSession.get(it) }
    }

    @Test
    fun prepareRunsSessionConstructionOffTheMainThread() =
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<android.app.Application>()
            val constructedOn = AtomicReference<Thread>()
            AppStartup.sessionFactory = { ctx ->
                constructedOn.set(Thread.currentThread())
                ChatSession.get(ctx)
            }
            val session = AppStartup.prepare(app, Dispatchers.IO)
            val thread = constructedOn.get()
            assertTrue("session factory must run", thread != null)
            assertFalse(
                "ChatSession.get must not run on the main thread, ran on ${thread.name}",
                thread == Looper.getMainLooper().thread,
            )
            assertSame(session, ChatSession.get(app))
        }

    @Test
    fun prepareRefusesTheMainDispatcher() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val thrown =
            runCatching { runBlocking { AppStartup.prepare(app, kotlinx.coroutines.Dispatchers.Main.immediate) } }
                .exceptionOrNull()
        assertTrue(
            "expected the main-thread check to fire, got $thrown",
            thrown is IllegalStateException && thrown.message?.contains("main thread") == true,
        )
    }
}
