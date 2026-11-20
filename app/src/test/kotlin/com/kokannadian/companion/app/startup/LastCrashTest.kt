package com.kokannadian.companion.app.startup

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Test builds keep the last crash's stack and show it once on the next launch; the crash itself still happens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LastCrashTest {
    @get:Rule val tmp = TemporaryFolder()

    @get:Rule val compose = createEmptyComposeRule()

    private val original = Thread.getDefaultUncaughtExceptionHandler()

    @After
    fun restore() {
        Thread.setDefaultUncaughtExceptionHandler(original)
    }

    @Test
    fun recorderWritesTheStackThenHandsTheCrashOn() {
        val file = tmp.root.resolve("nb/last-crash.txt")
        var handedOn: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, e -> handedOn = e }
        LastCrash.install(file)
        LastCrash.install(file) // idempotent: wraps once
        val handler = Thread.getDefaultUncaughtExceptionHandler()
        assertTrue(handler is LastCrash.Recorder)

        val boom = IllegalStateException("boom on launch")
        handler!!.uncaughtException(Thread.currentThread(), boom)

        assertSame("the original handler still gets the crash (nothing is swallowed)", boom, handedOn)
        val text = LastCrash.take(file)!!
        assertTrue(text, text.contains("java.lang.IllegalStateException: boom on launch"))
        assertTrue(text, text.contains("Thread: "))
        assertFalse("shown once", file.exists())
        assertNull(LastCrash.take(file))
    }

    @Test
    fun nextLaunchShowsTheRecordedCrashInADebugBuild() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.applicationInfo.flags = app.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE
        LastCrash.file(app).apply {
            parentFile?.mkdirs()
            writeText("Thread: main\njava.lang.IllegalStateException: recorded last time")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag(StartupErrorTags.SCREEN)).fetchSemanticsNodes().size == 1 }
            assertEquals(1, compose.onAllNodes(hasTestTag(StartupErrorTags.DETAILS)).fetchSemanticsNodes().size)
        }
        assertFalse(LastCrash.file(app).exists())
    }
}
