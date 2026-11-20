package com.kokannadian.companion.app.chat

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Collections

/** [ChatSession.scope] has the startup scope's silent handler: a failed child ends only itself; siblings keep running. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatSessionScopeHandlerTest {
    private val uncaught: MutableList<Throwable> = Collections.synchronizedList(mutableListOf())
    private var previous: Thread.UncaughtExceptionHandler? = null

    @Before fun watchUncaught() {
        previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, t -> uncaught += t }
    }

    @After fun restoreUncaught() {
        Thread.setDefaultUncaughtExceptionHandler(previous)
    }

    @Test fun `a failing child in the session scope is handled and its siblings keep running`() {
        val scope = ChatSession.get(ApplicationProvider.getApplicationContext<Application>()).scope
        assertNotNull(scope.coroutineContext[CoroutineExceptionHandler])
        var siblingRan = false
        val failed = scope.launch { throw IllegalStateException("resting check failed") }
        scope.launch { siblingRan = true }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(failed.isCancelled)
        assertTrue(siblingRan)
        assertTrue("SupervisorJob: the scope survives a failed child", scope.isActive)
        assertTrue("nothing reached the thread's uncaught handler: $uncaught", uncaught.isEmpty())
        val later = scope.launch { }
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(later.isCancelled)
        assertTrue(later.isCompleted)
    }
}
