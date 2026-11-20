package com.kokannadian.companion.app.overlay.voice

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.ViewGroup
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.overlay.OverlayService
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.android.VoiceFactory
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Cold launch of the push-to-talk entry (long-press on the floating bubble, [OverlayService.pushToTalkIntent]) on a
 * fresh install with no voice: no saved settings, no text-to-speech engine (Robolectric's package manager lists none,
 * and the engine's init is answered with ERROR), no RECORD_AUDIO grant and, by default, no microphone feature.
 * PushToTalkActivity must go through onCreate, onStart and onResume, its voice and chat start-up coroutines included,
 * without a crash, and end up either on the text-chat path (the screen up with voice reported unavailable, so replies
 * are shown as text, and Open chat when there's no mic) or sending the user to the main app's age screen/onboarding and finishing.
 *
 * The real ChatSession, VoiceFactory and AndroidTtsEngine run; only the platform is shaped (shadows). The guards'
 * failure paths (VoiceFactory.create or ChatSession.get throwing) have no seam to force a throw on a real launch, so
 * they are covered at the unit level in ChatVoiceStartTest. MainActivity's own launch is QA's LaunchSmokeTest (#391).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class PushToTalkColdLaunchTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val main get() = shadowOf(Looper.getMainLooper())
    private val uncaught = CopyOnWriteArrayList<Throwable>()
    private var previousHandler: Thread.UncaughtExceptionHandler? = null
    private var controller: ActivityController<PushToTalkActivity>? = null
    private var earlierSession: Any? = null

    @Before fun freshInstall() {
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        // A new process on a fresh install: no cached safety answers, nothing in the app's preferences.
        forgetSafetyPrefsInstance()
        // Same pattern as LaunchSmokeTest (#391): a ChatSession left by an earlier test in this sandbox would make the
        // launch skip the real ChatSession.get, so forget it here and put it back after.
        earlierSession = chatSessionField().get(null)
        chatSessionField().set(null, null)
        listOf(SafetyPrefs.FILE, "onboarding", "overlay").forEach {
            app
                .getSharedPreferences(it, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
        }
        ShadowTextToSpeech.reset()
        shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_MICROPHONE, false)
    }

    @After fun tearDown() {
        runCatching { controller?.pause()?.stop()?.destroy() }
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        ShadowTextToSpeech.reset()
        forgetSafetyPrefsInstance()
        // The session built here registered a process-lifecycle observer that is never removed; stop it so it can't
        // act in a later test, then restore the earlier one.
        (chatSessionField().get(null) as? ChatSession)?.takeIf { it !== earlierSession }?.scope?.cancel()
        chatSessionField().set(null, earlierSession)
    }

    @Test fun freshInstallSendsTheUserToTheMainAppAndFinishes() {
        assertFalse(PushToTalkGate.passed(app))
        val activity = launch()
        assertNoCrash("fresh install")
        // Before the age screen and onboarding there's no mic and no voice: straight to the main app, then close.
        assertTrue("finishes", activity.isFinishing)
        val next = shadowOf(activity).nextStartedActivity
        assertNotNull("starts the main app", next)
        assertEquals(MainActivity::class.java.name, next.component?.className)
        assertNull("no mic prompt before the gate", shadowOf(activity).nextStartedActivity)
        assertTrue("no TextToSpeech is bound before the gate", ShadowTextToSpeech.getLastTextToSpeechInstance() == null)
    }

    @Test fun pastTheGateWithNoTtsNoMicAndNoPermissionTheScreenRunsTextOnly() {
        passTheGate()
        val activity = launch()
        failTtsInit()
        assertHealthyTextOnly("no TTS, no mic", activity)
        // No microphone (K26): no hold-to-talk, Open chat leads to typing.
        assertTrue("Open chat is offered", shown(PushToTalkSession.OPEN_CHAT))
        assertFalse("voice knows there's no microphone (nothing listens)", voiceOf(activity)!!.hasMicrophone)
        assertFalse("RECORD_AUDIO is never granted by the launch", VoiceFactory.hasMicPermission(app))
    }

    @Test fun pastTheGateWithAMicButNoPermissionAndNoTtsTheScreenStillRuns() {
        passTheGate()
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_MICROPHONE, true)
        val activity = launch()
        failTtsInit()
        assertHealthyTextOnly("mic present, permission denied, no TTS", activity)
        assertFalse(VoiceFactory.hasMicPermission(app))
    }

    @Test fun aTtsEngineThatNeverAnswersTimesOutWithoutACrash() {
        passTheGate()
        val activity = launch()
        // No onInit at all (a disabled engine): AndroidTtsEngine.open's 5 s timeout ends it.
        settle(Duration.ofSeconds(7))
        assertHealthyTextOnly("TTS init never answers", activity)
    }

    @Test fun comingBackToTheScreenRechecksVoiceWithoutACrash() {
        passTheGate()
        val activity = launch()
        failTtsInit()
        // onResume re-binds the engine (refreshSpeechOutput); it fails again and voice stays off.
        controller!!.pause().resume()
        settle(Duration.ofSeconds(1))
        ShadowTextToSpeech.getLastTextToSpeechInstance()?.let { shadowOf(it).onInitListener.onInit(TextToSpeech.ERROR) }
        settle(Duration.ofSeconds(1))
        assertHealthyTextOnly("resume after no TTS", activity)
    }

    // --- helpers (this file only; nothing shared with LaunchSmokeTest) ---

    private fun passTheGate() {
        val safety = SafetyPrefs.get(app)
        safety.ageConfirmedAdult = true
        safety.noticeAcknowledged = true
        OnboardingPrefs(app).done = true
        assertTrue(PushToTalkGate.passed(app))
    }

    private fun launch(): PushToTalkActivity {
        val c =
            try {
                Robolectric.buildActivity(PushToTalkActivity::class.java, OverlayService.pushToTalkIntent(app)).setup()
            } catch (t: Throwable) {
                uncaught += t
                assertNoCrash("onCreate/onStart/onResume")
                error("unreachable")
            }
        controller = c
        // The start-up coroutines: ChatSession on the main looper, its file work on IO threads, then VoiceFactory.
        val deadline = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < deadline && uncaught.isEmpty() && !c.get().isFinishing && !composed(c.get())) {
            main.idle()
            if (!composed(c.get())) Thread.sleep(20)
        }
        settle(Duration.ofSeconds(1))
        return c.get()
    }

    /** Answers the TextToSpeech bind with ERROR, as a disabled or missing engine does. */
    private fun failTtsInit() {
        settle(Duration.ofMillis(200))
        val tts = ShadowTextToSpeech.getLastTextToSpeechInstance()
        assertNotNull("VoiceFactory tried to bind the system TTS engine", tts)
        shadowOf(tts).onInitListener.onInit(TextToSpeech.ERROR)
        settle(Duration.ofSeconds(1))
    }

    private fun assertHealthyTextOnly(
        case: String,
        activity: PushToTalkActivity,
    ) {
        assertNoCrash(case)
        assertEquals("$case: lifecycle", Lifecycle.State.RESUMED, activity.lifecycle.currentState)
        assertFalse("$case: the screen stays up", activity.isFinishing)
        assertTrue("$case: the push-to-talk screen composed", composed(activity))
        assertTrue("$case: the title is on screen", shown("Talk to "))
        // Voice started (no crash, not the null fallback) and knows it can't speak: replies will be shown as text.
        val voice = voiceOf(activity)
        assertNotNull("$case: the screen's voice started", voice)
        assertNotNull("$case: speech output is reported unavailable", voice!!.speechUnavailable.value)
        assertNoCrash(case)
    }

    private fun settle(total: Duration) {
        val step = Duration.ofMillis(100)
        repeat((total.toMillis() / step.toMillis()).toInt().coerceAtLeast(1)) {
            main.idleFor(step)
            Thread.sleep(5) // let IO-thread hops post back
            main.idle()
        }
    }

    private fun composed(activity: PushToTalkActivity): Boolean {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return false
        return content.childCount > 0 && shown("Talk to ")
    }

    private fun shown(text: String): Boolean =
        runCatching {
            compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }.getOrDefault(false)

    private fun assertNoCrash(case: String) {
        if (uncaught.isEmpty()) return
        fail("$case: the launch threw ${uncaught.size} exception(s): ${uncaught.joinToString { it.stackTraceToString() }}")
    }

    private fun voiceOf(activity: PushToTalkActivity): VoiceController? {
        val f = PushToTalkActivity::class.java.getDeclaredField("voice")
        f.isAccessible = true
        return f.get(activity) as VoiceController?
    }

    private fun chatSessionField() = ChatSession::class.java.getDeclaredField("instance").apply { isAccessible = true }

    /** SafetyPrefs caches one instance per process; a fresh install is a new process, so the test forgets it. */
    private fun forgetSafetyPrefsInstance() {
        val f = SafetyPrefs::class.java.getDeclaredField("instance")
        f.isAccessible = true
        f.set(null, null)
    }
}
