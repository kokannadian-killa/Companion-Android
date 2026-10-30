package com.kokannadian.companion.app.store

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatActivity
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.onboarding.OnboardingScreen
import com.kokannadian.companion.app.onboarding.StubPermissionRequester
import com.kokannadian.companion.app.overlay.OverlayBounds
import com.kokannadian.companion.app.overlay.OverlayService
import com.kokannadian.companion.app.overlay.OverlayStateMachine
import com.kokannadian.companion.app.overlay.pinAvatarClock
import com.kokannadian.companion.app.overlay.unpinAvatarClock
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.avatar.OverlaySpriteView
import com.kokannadian.companion.chat.compliance.ChatBuild
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File
import java.time.Duration

/**
 * Store screenshot captures (docs/store-assets/screenshots/README.md, "Captures"): the real chat and onboarding
 * screens, rendered by Robolectric's native graphics from the shipped Composables, sprites and strings, driven
 * through the real ChatSession (intent parser, approval cards, PersonaLines). Nothing here is mocked UI.
 *
 * Opt-in: skipped unless STORE_CAPTURES_OUT names an output directory, so normal test runs never write files.
 *   STORE_CAPTURES_OUT=/abs/dir ./gradlew :app:testDebugUnitTest --tests '*StoreScreenCaptureTest*'
 * Output: 1080x2184 app-window PNGs (360x728 dp at xxhdpi). design/scripts/make_store_captures.py adds the 84 px
 * status bar (system chrome) to make 1080x2268 phone screens; compose.py adds the device frame and caption.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreScreenCaptureTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val out: File? = System.getenv("STORE_CAPTURES_OUT")?.let(::File)

    /** Compose's test clock drives recomposition and animations deterministically (the plain looper doesn't). */
    @get:Rule val compose = createEmptyComposeRule()

    @Before fun setUp() {
        assumeTrue("set STORE_CAPTURES_OUT to capture store screens", out != null)
        out!!.mkdirs()
        pinAvatarClock(10) // daytime poses
        shadowOf(app).grantPermissions(
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR,
        )
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        // A clock app that handles SET_TIMER, as on a real phone.
        val ri =
            ResolveInfo().apply {
                activityInfo =
                    ActivityInfo().apply {
                        packageName = "com.example.clock"
                        name = "com.example.clock.TimerActivity"
                        applicationInfo = ApplicationInfo().apply { packageName = "com.example.clock" }
                        exported = true
                    }
            }
        shadowOf(app.packageManager).addResolveInfoForIntent(Intent("android.intent.action.SET_TIMER"), ri)
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName("com.example.clock", "com.example.clock.TimerActivity"))
        // Two ordinary launcher apps (MAIN/LAUNCHER, what AndroidAppCatalog lists) for the open-app frame.
        installLauncherApp("com.example.camera", "Camera")
        installLauncherApp("com.example.calculator", "Calculator")
        freshSession()
        compose.mainClock.autoAdvance = false
    }

    private fun installLauncherApp(
        pkg: String,
        label: String,
    ) {
        val spm = shadowOf(app.packageManager)
        spm.installPackage(
            PackageInfo().apply {
                packageName = pkg
                applicationInfo =
                    ApplicationInfo().apply {
                        packageName = pkg
                        nonLocalizedLabel = label
                    }
            },
        )
        val cn = ComponentName(pkg, "$pkg.MainActivity")
        spm.addActivityIfNotPresent(cn).apply { nonLocalizedLabel = label }
        spm.addIntentFilterForActivity(
            cn,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    @After fun tearDown() {
        unpinAvatarClock()
        ChatSession.nativeOverrideForTests = null
        ChatBuild.nativeOverrideForTests = null
    }

    /** The session is process-wide; each frame starts from an empty conversation. */
    private fun freshSession() {
        for (c in listOf(ChatSession::class.java, SafetyPrefs::class.java)) {
            val f = c.getDeclaredField("instance")
            f.isAccessible = true
            f.set(null, null)
        }
        // The frames show the chat answering (Echo + intents). Under verify-native.sh the build has CHAT_NATIVE=true and
        // no model is downloaded here, so ordinary sends would be held behind the "getting ready" card; pin the
        // no-native path so the frames are the same in both runs.
        ChatSession.nativeOverrideForTests = false
        // The store frames show the release copy (Lead): every copy gate keyed to ChatBuild reads "native compiled in",
        // as in every release build, while the session above still answers with Echo + intents for deterministic sends.
        ChatBuild.nativeOverrideForTests = true
        // An adult who has already passed the age screen, the AI notice and onboarding (what a returning user sees).
        SafetyPrefs.get(app).apply {
            ageConfirmedAdult = true
            confirmedOn = "2026-10-29"
            noticeAcknowledged = true
        }
        OnboardingPrefs(app).done = true
    }

    private val session get() = ChatSession.get(app)

    private fun step() {
        compose.mainClock.advanceTimeBy(16)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
    }

    private fun settle(
        ms: Long = 300,
        until: (() -> Boolean)? = null,
    ) {
        val end = System.currentTimeMillis() + if (until == null) ms else 8_000
        while (System.currentTimeMillis() < end) {
            step()
            if (until?.invoke() == true) break
            Thread.sleep(5)
        }
        repeat(120) { step() } // 2 s of frames: her reaction delay, the list's scroll to the end, the avatar pose
    }

    private fun say(text: String) {
        session.submit(text) {}
        settle {
            session.controller.state.value
                .let { !it.busy }
        }
    }

    private fun allow() {
        session.confirm(true)
        settle {
            session.controller.state.value
                .let { !it.busy && it.pending == null }
        }
    }

    private fun snap(
        activity: Activity,
        name: String,
    ) {
        val v = activity.window.decorView
        val w = 1080
        val h = 2184
        // Let Compose apply the latest state and run its frames (recomposition, the list's scroll to the end).
        repeat(60) { step() }
        v.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File(out, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("capture: $name state=${session.controller.state.value}")
    }

    private fun tap(
        activity: Activity,
        x: Float,
        y: Float,
    ) {
        val v = activity.window.decorView
        val t = SystemClock.uptimeMillis()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_UP, x, y, 0))
        settle(600)
    }

    /** Frame 02: light chat, a finished timer request, then "remind me…" with its approval card. */
    @Test fun chatReminderLight() {
        val c = Robolectric.buildActivity(ChatActivity::class.java).setup()
        settle(800)
        say("set a 10 min timer for pasta")
        allow()
        say("Remind me to call Mom tomorrow at 9am")
        snap(c.get(), "chat-reminder-light.png")
        c.pause().stop().destroy()
    }

    /** Frame 05: dark chat adding a calendar event, approval card showing. */
    @Config(qualifiers = "+night")
    @Test
    fun chatCalendarDark() {
        val c = Robolectric.buildActivity(ChatActivity::class.java).setup()
        settle(800)
        say("add dentist to my calendar tomorrow at 3pm")
        snap(c.get(), "chat-calendar-dark.png")
        c.pause().stop().destroy()
    }

    /**
     * Frame 07: opening an app from the chat: "open the Calculator app" and its open-app approval card. One exchange,
     * so the request stays in view under the avatar (a second exchange scrolled it off the top).
     */
    @Test fun chatOpenApp() {
        val c = Robolectric.buildActivity(ChatActivity::class.java).setup()
        settle(800)
        say("open the Calculator app")
        snap(c.get(), "chat-open-app.png")
        c.pause().stop().destroy()
    }

    /** Frame 08: Settings > Safety & reports (the published safety protocol and in-app reporting), via the chat's Settings. */
    @Test fun settingsSafety() {
        val c = Robolectric.buildActivity(ChatActivity::class.java).setup()
        settle(800)
        // Scrolling animates, so let the test clock run on its own while Compose performs the taps and scrolls.
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Safety & reports").performScrollTo().performClick()
        compose.onNodeWithText("Safety & reports").performScrollTo() // the page title: back to the top, as on opening it
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        settle(400)
        snap(c.get(), "settings-safety.png")
        c.pause().stop().destroy()
    }

    /**
     * Native retake of frame 08 (RETAKE-NATIVE.md; not one of the current frames): Settings › Safety & reports scrolled
     * to the bottom, plus settings-safety-age.json with the crop (Age heading to the bottom of the window).
     */
    @Test fun settingsSafetyFromAge() {
        val c = Robolectric.buildActivity(ChatActivity::class.java).setup()
        settle(800)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Safety & reports").performScrollTo().performClick()
        compose.waitForIdle()
        SafetyAgeFrame.scrollToBottom(compose)
        val crop = SafetyAgeFrame.crop(compose)
        val pageTop = SafetyAgeFrame.pageTop(compose)
        compose.mainClock.autoAdvance = false
        settle(400)
        snap(c.get(), "settings-safety-age.png")
        File(out, "settings-safety-age.json").writeText(SafetyAgeFrame.cropJson(crop, pageTop))
        c.pause().stop().destroy()
    }

    /**
     * Frames 03 and 04: onboarding Hello and Abilities. With Maya the only selectable companion (roster gate) there is
     * no picker page, so Hello is page 1 and Abilities page 2.
     */
    @Test fun onboardingPages() {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        c.get().setContent {
            CompanionTheme(darkTheme = false) {
                Surface { OnboardingScreen(StubPermissionRequester(), sdkInt = 34, chatBackend = ChatBuild.backendKind) {} }
            }
        }
        settle(800)
        val next = { tap(c.get(), 540f, 2184f - 48f - 78f) } // the full-width Next button: 16dp margin, 52dp tall
        snap(c.get(), "onboarding-hello.png")
        next()
        snap(c.get(), "onboarding-abilities.png")
        c.pause().stop().destroy()
    }

    /**
     * Frame 01: Maya as the overlay draws her (OverlaySpriteView, the shipped strips, OverlayService's 72x96 dp
     * window, OverlayStateMachine's start spot on the bottom edge of a 1080x2268 screen with a 24 dp gesture bar).
     * Transparent PNG plus her window position; make_store_captures.py puts her on a plain home screen.
     */
    @Test fun overlayMaya() {
        val screenW = 1080
        val screenH = 2268
        val navBottom = 24 * 3 // gesture nav bar, 24 dp at xxhdpi
        val b =
            OverlayBounds(
                screenW = screenW,
                screenH = screenH,
                floorY = screenH - navBottom,
                winW = OverlayService.MAYA_W_DP * 3,
                winH = OverlayService.MAYA_H_DP * 3,
                topY = 28 * 3,
            )
        val f = OverlayStateMachine(b).frame()
        val v = OverlaySpriteView(app)
        v.show(f.clip, f.frame)
        v.measure(
            View.MeasureSpec.makeMeasureSpec(b.winW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(b.winH, View.MeasureSpec.EXACTLY),
        )
        v.layout(0, 0, b.winW, b.winH)
        val bmp = Bitmap.createBitmap(b.winW, b.winH, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File(out, "overlay-maya.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(
            out,
            "overlay-maya.json",
        ).writeText("""{"x":${f.x},"y":${f.y},"w":${b.winW},"h":${b.winH},"screenW":$screenW,"screenH":$screenH}""")
        println("overlay frame $f")
    }
}
