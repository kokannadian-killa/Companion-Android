package com.kokannadian.companion.app.launch

import android.app.Application
import android.content.Context
import android.os.Looper
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.CompanionApplication
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.startup.LastCrash
import com.kokannadian.companion.app.startup.StartupErrorTags
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Launch smoke gate, JVM half (docs/qa/LAUNCH-SMOKE-GATE.md). Starts the real launcher [MainActivity] under the real
 * [CompanionApplication] taken from the merged manifest (no `@Config(application = ...)` override), so the real
 * process graph runs: ActionsStartup (manifest ContentProvider), AppStartup.prepare -> ChatSession (CompanionSettings
 * DataStore, Licensing, ToolRegistry/ActionsGraph, PersonaPrompt, voice), OverlayController, then setContent.
 * Nothing is faked or stubbed.
 *
 * What this does NOT cover (the device half, tools/launch-smoke.sh, does): native libraries (libsherpa-onnx-jni.so is
 * arm64-v8a only in the candidate APK and Robolectric runs on the host JVM, so any JNI load either no-ops or fails
 * differently here), real ART/dex verification, the real package manager's install/upgrade path, OEM ROM behaviour.
 *
 * Case 2 pre-seeds the app-private state an install of v0.0.1-2e5fd46 leaves behind after a user got past the age
 * screen, the AI notice and onboarding, in the exact on-disk shapes 2e5fd462's code writes (SafetyPrefs, OnboardingPrefs,
 * OverlayPrefs, JsonFileReminderStore schema v2 incl. a legacy v1 string repeat, JsonFileNoteStore v1). The storage
 * code for these files is byte-identical between 2e5fd462 and be0577ff, so writing the same keys/JSON here equals what
 * the phone has. A returning user skips AgeScreen/onboarding and lands straight on ChatScreen, which a fresh-install
 * launch never reaches; that is the point of this case.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35]) // minSdk, then the two newest Robolectric 4.14.1 can run (no 36 yet: the device half covers Android 16)
class LaunchSmokeTest {
    /** Finds the Compose hierarchy of whatever activity is resumed (MainActivity, launched by the test itself). */
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val uncaught = CopyOnWriteArrayList<Throwable>()
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    @Before fun setUp() {
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        // Chained, not replaced: the app's own LastCrash recorder (installed by CompanionApplication) still sees it.
        val chained = previousHandler
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            uncaught += e
            runCatching { chained?.uncaughtException(t, e) }
        }
        waitForActionsStartup()
        originals = SINGLETONS.associateWith { singleton(it) }
        resetProcessSingletons()
    }

    @After fun tearDown() {
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        waitForActionsStartup()
        // The ChatSession this test built registered a ProcessLifecycleOwner ON_START observer (offerPendingResume) that
        // is never removed. Cancel its scope so it can't take another test's pending get_app resume (it did:
        // ResumeOverlayTest.processStartWithTheChatInFrontOffersOneCard[26]), then put the earlier instances back so
        // later tests in this sandbox see the process state they would have seen without this class.
        (singleton(CHAT_SESSION) as? ChatSession)?.takeIf { it !== originals[CHAT_SESSION] }?.scope?.cancel()
        originals.forEach { (name, value) -> setSingleton(name, value) }
    }

    @Test fun usesTheRealApplicationClassFromTheMergedManifest() {
        assertTrue("Robolectric must run the manifest's CompanionApplication, got ${app.javaClass.name}", app is CompanionApplication)
    }

    @Test fun freshInstall_launcherReachesResumedAndComposes() {
        // A fresh install must land on the age screen (STORE.md §6.3 R6), proving first composition really ran.
        launchAndAssertHealthy("fresh install", expectText = "What year were you born?")
    }

    @Test fun upgradeFrom2e5fd46State_launcherReachesResumedAndComposes() {
        seed2e5fd46ReturningUser(app)
        // ActionsStartup already ran for this Application with empty files; forget it so the seeded files are read.
        resetProcessSingletons()
        // A returning user skips the age screen, the notice and onboarding and lands on ChatScreen (input placeholder).
        launchAndAssertHealthy("upgrade from 2e5fd46 state", expectText = "Say something", rejectText = "What year were you born?")
    }

    /**
     * be0577f closed on launch on Ko's phone, so a user updating from it may have stopped anywhere in first run. Its
     * storage code and keys are identical to 2e5fd462 (checked by QA: same SharedPreferences names/keys, DataStore keys,
     * JSON schemas). Case: it closed after the age screen, before the AI notice was acknowledged.
     */
    @Test fun upgradeFromBe0577fClosedBeforeNotice_landsOnTheNotice() {
        seedBe0577fPartialUser(app, noticeAcknowledged = false)
        resetProcessSingletons()
        launchAndAssertHealthy("upgrade from be0577f (closed before the notice)", expectText = "I understand", rejectText = "Say something")
    }

    /** Case: it closed during onboarding, leaving partial Piper voice and model downloads behind (#413, #414, #417). */
    @Test fun upgradeFromBe0577fClosedMidOnboarding_withPartialDownloads_landsOnSetup() {
        seedBe0577fPartialUser(app, noticeAcknowledged = true)
        File(
            app.noBackupFilesDir,
            "piper/en_US-amy-medium/en_US-amy-medium.onnx.part",
        ).apply { parentFile?.mkdirs() }.writeBytes(ByteArray(4096))
        File(app.noBackupFilesDir, "piper/shared/cmudict.dict.part").apply { parentFile?.mkdirs() }.writeBytes(ByteArray(1024))
        File(app.noBackupFilesDir, "models/model.gguf.part").apply { parentFile?.mkdirs() }.writeBytes(ByteArray(4096))
        resetProcessSingletons()
        launchAndAssertHealthy(
            "upgrade from be0577f (closed mid-onboarding, partial downloads)",
            expectText = "Hi, I'm Maya!",
            rejectText = "What year were you born?",
        )
    }

    private fun launchAndAssertHealthy(
        case: String,
        expectText: String,
        rejectText: String? = null,
    ) {
        val main = shadowOf(Looper.getMainLooper())
        var composed = false
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val deadline = System.currentTimeMillis() + 60_000
                while (!composed && System.currentTimeMillis() < deadline && uncaught.isEmpty()) {
                    main.idle()
                    scenario.onActivity { a -> composed = a.findViewById<ViewGroup>(android.R.id.content).childCount > 0 }
                    if (!composed) Thread.sleep(50)
                }
                // Let first composition, LaunchedEffects and the first frames run (virtual time, main looper only).
                repeat(30) { main.idleFor(Duration.ofMillis(100)) }
                assertNoCrash(case)
                assertTrue("$case: setContent never ran within 60 s (AppStartup.prepare did not finish)", composed)
                assertEquals("$case: lifecycle", Lifecycle.State.RESUMED, scenario.state)
                scenario.onActivity { a -> assertFalse("$case: activity is finishing", a.isFinishing) }
                // #393 startup guard: a startup failure no longer throws, it shows StartupErrorScreen (and a crash on the
                // previous run shows the LastCrash variant of it). Either one here is a FAIL, with the screen's details.
                val errorScreen = compose.onAllNodesWithTag(StartupErrorTags.SCREEN, useUnmergedTree = true).fetchSemanticsNodes()
                if (errorScreen.isNotEmpty()) {
                    val details =
                        compose
                            .onAllNodesWithTag(StartupErrorTags.DETAILS, useUnmergedTree = true)
                            .fetchSemanticsNodes()
                            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
                            .joinToString("\n")
                    fail("$case: StartupErrorScreen is shown instead of the app:\n$details")
                }
                val lastCrashTitle = app.getString(R.string.last_crash_title, app.getString(R.string.app_name))
                assertTrue(
                    "$case: the LastCrash notice is shown",
                    compose.onAllNodesWithText(lastCrashTitle, useUnmergedTree = true).fetchSemanticsNodes().isEmpty(),
                )
                scenario.onActivity { a ->
                    assertTrue("$case: MainActivity.sessionUsable is false (startup guard tripped)", a.sessionUsable)
                }
                assertFalse("$case: a crash was recorded (${LastCrash.FILE_NAME})", LastCrash.file(app).exists())
                val shown = compose.onAllNodesWithText(expectText, substring = true, useUnmergedTree = true).fetchSemanticsNodes()
                assertTrue("$case: expected \"$expectText\" on screen after launch", shown.isNotEmpty())
                rejectText?.let { r ->
                    val wrong = compose.onAllNodesWithText(r, substring = true, useUnmergedTree = true).fetchSemanticsNodes()
                    assertTrue("$case: \"$r\" is on screen; the seeded state was not read", wrong.isEmpty())
                }
                assertNoCrash(case)
            }
        } catch (t: Throwable) {
            if (t is AssertionError && uncaught.isEmpty()) throw t
            uncaught += t
            assertNoCrash(case)
        }
    }

    private fun assertNoCrash(case: String) {
        if (uncaught.isEmpty()) return
        val sw = StringWriter()
        PrintWriter(sw).use { pw -> uncaught.forEach { it.printStackTrace(pw) } }
        fail("$case: launch threw ${uncaught.size} exception(s):\n$sw")
    }

    /** Waits for the reminders start-up thread of the current Application (ActionsStartup) so it can't race a reset. */
    private fun waitForActionsStartup() {
        runCatching {
            val f = Class.forName("com.kokannadian.companion.actions.ActionsStartup").getDeclaredField("startupThread")
            f.isAccessible = true
            (f.get(null) as Thread?)?.join(10_000)
        }
    }

    /**
     * The app's process singletons outlive one Robolectric test (same sandbox, new Application each test). Clearing
     * them is what a new process does; it is not a fake: the next launch builds the real graph from scratch.
     */
    private fun resetProcessSingletons() {
        // A session built earlier in this test (none today, but the upgrade case resets twice) must not keep observing.
        (singleton(CHAT_SESSION) as? ChatSession)?.takeIf { it !== originals[CHAT_SESSION] }?.scope?.cancel()
        SINGLETONS.forEach { setSingleton(it, null) }
    }

    private var originals: Map<String, Any?> = emptyMap()

    private fun field(name: String) = Class.forName(name).getDeclaredField("instance").apply { isAccessible = true }

    private fun singleton(name: String): Any? = runCatching { field(name).get(null) }.getOrNull()

    private fun setSingleton(
        name: String,
        value: Any?,
    ) {
        runCatching { field(name).set(null, value) }
    }

    companion object {
        private const val CHAT_SESSION = "com.kokannadian.companion.app.chat.ChatSession"
        private val SINGLETONS =
            listOf(
                CHAT_SESSION,
                "com.kokannadian.companion.app.licensing.Licensing",
                "com.kokannadian.companion.app.safety.SafetyPrefs",
                "com.kokannadian.companion.actions.ActionsGraph",
            )

        /** be0577f's first-run state when it closed early: an adult age result, optionally the notice; onboarding not done. */
        fun seedBe0577fPartialUser(
            context: Context,
            noticeAcknowledged: Boolean,
        ) {
            context
                .getSharedPreferences("safety", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("age_confirmed_adult", true)
                .putString("age_confirmed_on", "2026-11-19")
                .putBoolean("onboarding_notice_acknowledged", noticeAcknowledged)
                .commit()
            context
                .getSharedPreferences("onboarding", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("done_v1", false)
                .commit()
        }

        /**
         * What v0.0.1-2e5fd46 leaves in app-private storage for a user who passed the age screen, the AI notice and
         * onboarding, set one reminder of each storage shape and saved one note. Keys and JSON shapes copied from
         * 2e5fd462: SafetyPrefs.kt, OnboardingPrefs.kt, OverlayPrefs.kt, Reminder.toStorageJson / JsonFileReminderStore
         * (schema v2; v1 string repeat still on disk for very old entries), JsonFileNoteStore (version 1).
         * Preferences DataStore files (companion_settings, voice_settings, licensing) are not seeded: their code is
         * unchanged between the two commits and a fresh store is what a user who never touched Settings has.
         */
        fun seed2e5fd46ReturningUser(context: Context) {
            val now = System.currentTimeMillis()
            context
                .getSharedPreferences("safety", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("age_confirmed_adult", true)
                .putString("age_confirmed_on", "2026-11-16")
                .putBoolean("onboarding_notice_acknowledged", true)
                .putLong("last_activity_at", now - 60_000)
                .putLong("ai_notice_last_shown_at", now - 120_000)
                .commit()
            context
                .getSharedPreferences("onboarding", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("done_v1", true)
                .commit()
            context
                .getSharedPreferences("overlay", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("enabled_v1", false)
                .commit()
            val day = 86_400_000L
            File(context.filesDir, "companion_reminders.json").writeText(
                """
                {"version":2,"reminders":[
                 {"id":"r-once","text":"call mom","at_epoch_ms":${now + day},"created_at_epoch_ms":${now - day},"zone":"America/Edmonton"},
                 {"id":"r-weekly","text":"gym","at_epoch_ms":${now + 2 * day},"created_at_epoch_ms":${now - day},
                  "repeat":{"freq":"weekly","days":["MON","WED"]},"zone":"America/Edmonton","anchor":"2026-11-16T07:30","occurrence":3},
                 {"id":"r-monthly","text":"rent","at_epoch_ms":${now + 3 * day},"created_at_epoch_ms":${now - day},
                  "repeat":{"freq":"monthly","count":12},"zone":"America/Edmonton","anchor":"2026-11-01T09:00"},
                 {"id":"r-missed","text":"water plants","at_epoch_ms":${now - day},"created_at_epoch_ms":${now - 2 * day},
                  "repeat":"daily","missed":true,"ai_written":true}
                ]}
                """.trimIndent(),
            )
            File(context.filesDir, "companion_notes.json").writeText(
                """{"version":1,"notes":[{"id":"n1","title":null,"body":"buy milk","created_at_epoch_ms":${now - day},"ai_written":true}]}""",
            )
        }
    }
}
