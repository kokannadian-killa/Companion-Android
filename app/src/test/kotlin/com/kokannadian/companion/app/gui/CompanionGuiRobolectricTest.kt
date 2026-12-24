package com.kokannadian.companion.app.gui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatActivity
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.onboarding.OnboardingScreen
import com.kokannadian.companion.app.onboarding.StubPermissionRequester
import com.kokannadian.companion.app.overlay.OverlayController
import com.kokannadian.companion.app.overlay.OverlayToggleCard
import com.kokannadian.companion.app.safety.AgeScreen
import com.kokannadian.companion.app.safety.AgeScreenCopy
import com.kokannadian.companion.app.safety.OnboardingNoticeScreen
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.app.settings.CompanionSettings
import com.kokannadian.companion.app.settings.SettingsScreen
import com.kokannadian.companion.app.ui.theme.CompanionPalettes
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.chat.compliance.InMemoryAgeStore
import com.kokannadian.companion.chat.report.ReportStore
import com.kokannadian.companion.chat.report.ReportsRepository
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.file.Files
import java.time.Duration

/**
 * GUI smoke for every companion, in place of the emulator smoke (the box can't use /dev/kvm). Robolectric with native
 * graphics renders the shipped Composables, in [CompanionTheme], light and dark, for Maya and the three gated companions
 * (Juno `adult_woman`, Kai `young_man`, Rowan `adult_man`; names and ids from [CompanionRoster], nothing else about them is
 * shown or added). Per companion and theme it checks:
 *  - onboarding: the age screen, the AI notice and the first setup page ("Hi, I'm <name>!");
 *  - Settings: the main page with the companion's name;
 *  - the "Show <name> on your home screen" overlay card;
 *  - the chat: the real [ChatActivity] for a returning adult, where the roster gate still shows Maya for a gated
 *    companion (selecting one is refused), and Maya herself for Maya.
 * Each screen is also drawn to a bitmap: it must not be blank, and its top-left pixel must be the active theme's
 * background, read from [MaterialTheme.colorScheme] inside the composition. So when CompanionTheme starts taking the
 * companion (Actions, feature/character-theme), change only [themed] and these tests check every companion's palette.
 *
 * Bitmaps are written only when QA_GUI_CAPTURES_OUT names a directory (nothing is committed or written by default).
 * Process singletons the chat builds are reset and its session scope cancelled after each test, as in LaunchSmokeTest.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompanionGuiRobolectricTest(
    private val companionId: String,
    private val dark: Boolean,
) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} dark={1}")
        fun params(): List<Array<Any>> = CompanionRoster.all.flatMap { p -> listOf(arrayOf<Any>(p.id, false), arrayOf<Any>(p.id, true)) }

        private val SINGLETONS =
            listOf(
                "com.kokannadian.companion.app.chat.ChatSession",
                "com.kokannadian.companion.app.licensing.Licensing",
                "com.kokannadian.companion.app.safety.SafetyPrefs",
            )
    }

    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val profile: CompanionProfile = CompanionRoster.byId(companionId)
    private val name = profile.defaultName
    private val out: File? = System.getenv("QA_GUI_CAPTURES_OUT")?.let(::File)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tmp: File = Files.createTempDirectory("qa-gui").toFile()
    private val activities = mutableListOf<ActivityController<*>>()
    private var originals: Map<String, Any?> = emptyMap()
    private var scheme: ColorScheme? = null

    @Before fun setUp() {
        originals = SINGLETONS.associateWith { singleton(it) }
        SINGLETONS.forEach { setSingleton(it, null) }
        ChatSession.nativeOverrideForTests = false // Echo + intents, no model wait, in both verify.sh and verify-native.sh
    }

    @After fun tearDown() {
        activities.asReversed().forEach { runCatching { it.pause().stop().destroy() } }
        (singleton(SINGLETONS[0]) as? ChatSession)?.takeIf { it !== originals[SINGLETONS[0]] }?.scope?.cancel()
        originals.forEach { (n, v) -> setSingleton(n, v) }
        ChatSession.nativeOverrideForTests = null
        ChatBuild.nativeOverrideForTests = null
        scope.cancel()
        tmp.deleteRecursively()
    }

    /** Each companion's own palette (ungated placeholders for Juno, Kai and Rowan) in light and dark. */
    @Composable
    private fun themed(content: @Composable () -> Unit) {
        CompanionTheme(darkTheme = dark, companion = profile, palette = CompanionPalettes.forProfile(profile) { true }) {
            scheme = MaterialTheme.colorScheme
            Surface(color = MaterialTheme.colorScheme.background) { content() }
        }
    }

    private fun host(content: @Composable () -> Unit): ComponentActivity {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        activities += c
        c.get().setContent { themed(content) }
        settle()
        return c.get()
    }

    private fun settle() {
        compose.waitForIdle()
        repeat(20) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)) }
        compose.waitForIdle()
    }

    private fun shows(
        text: String,
        substring: Boolean = false,
    ) = assertTrue(
        "$companionId dark=$dark: \"$text\" not on screen",
        compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
    )

    /** Draws the window, checks it isn't blank and (for [themed] screens) that it uses the active theme's background. */
    private fun capture(
        activity: ComponentActivity,
        screen: String,
        checkBackground: Boolean = true,
    ) {
        val v = activity.window.decorView
        val w = 1080
        val h = 2184
        v.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val distinct =
            px
                .asSequence()
                .distinct()
                .take(3)
                .count()
        assertTrue("$companionId dark=$dark $screen: the drawn screen is blank (one colour)", distinct > 1)
        if (checkBackground) {
            val bg = scheme!!.background.toArgb()
            assertEquals("$companionId dark=$dark $screen: top-left pixel is not the theme background", bg, bmp.getPixel(2, 2))
        }
        out?.let {
            it.mkdirs()
            File(it, "$companionId-${if (dark) "dark" else "light"}-$screen.png").outputStream().use { o ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, o)
            }
        }
    }

    @Test fun onboardingAgeGate() {
        val a = host { AgeScreen(InMemoryAgeStore()) {} }
        shows(AgeScreenCopy.TITLE)
        shows(AgeScreenCopy.PROMPT)
        capture(a, "age")
    }

    @Test fun onboardingNotice() {
        val a = host { OnboardingNoticeScreen {} }
        shows("Before you chat")
        shows("I understand")
        capture(a, "notice")
    }

    @Test fun onboardingSetupHello() {
        val a =
            host {
                OnboardingScreen(
                    StubPermissionRequester(),
                    companionName = name,
                    sdkInt = 34,
                    selectedCompanion = companionId,
                    companionNames = mapOf(companionId to name),
                ) {}
            }
        shows("Hi, I'm $name!")
        capture(a, "onboarding-hello")
    }

    @Test fun settingsMain() {
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(tmp, "companion_settings.preferences_pb") }
        val settings = CompanionSettings(store) { true } // per-companion storage as if every companion's art shipped
        val reports = ReportsRepository(ReportStore(File(tmp, "reports")), "qa-gui", scope)
        val a =
            host {
                SettingsScreen(
                    companionName = name,
                    reports = reports,
                    onRename = { _, done -> done(true) },
                    onResetName = {},
                    companion = settings,
                    defaultName = name,
                    onClose = {},
                )
            }
        shows("Done")
        shows(name, substring = true)
        capture(a, "settings")
    }

    @Test fun overlayCard() {
        assumeTrue("overlay is off in this flavor", OverlayController.OVERLAY_AVAILABLE)
        val a = host { OverlayToggleCard(companionName = name) }
        shows("Show $name on your home screen")
        capture(a, "overlay-card")
    }

    /** The real chat for a returning adult. The roster gate refuses a gated pick, so the chat stays Maya's. */
    @Test
    fun chatScreen() {
        assumeTrue("the real ChatActivity draws in the app's own (system light/dark) theme: run once per companion", !dark)
        SafetyPrefs.get(app).apply {
            ageConfirmedAdult = true
            confirmedOn = "2026-11-21"
            noticeAcknowledged = true
        }
        OnboardingPrefs(app).done = true
        val accepted = runBlocking { CompanionSettings(app).selectCompanion(companionId) }
        assertEquals(
            "$companionId: selectable is ${CompanionRoster.isSelectable(profile)}",
            CompanionRoster.isSelectable(profile),
            accepted,
        )
        val c = Robolectric.buildActivity(ChatActivity::class.java).setup()
        activities += c
        settle()
        shows("Say something")
        val drawn = CompanionRoster.selectableById(companionId).defaultName
        assertTrue(
            "$companionId: the chat avatar isn't labelled $drawn",
            compose.onAllNodes(hasContentDescription(drawn, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
        )
        if (!CompanionRoster.isSelectable(profile)) {
            assertFalse(
                "$companionId is gated but the chat shows $name",
                compose
                    .onAllNodes(
                        hasContentDescription(name, substring = true),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                    .isNotEmpty(),
            )
        }
        capture(c.get(), "chat", checkBackground = false)
    }

    private fun field(n: String) = Class.forName(n).getDeclaredField("instance").apply { isAccessible = true }

    private fun singleton(n: String): Any? = runCatching { field(n).get(null) }.getOrNull()

    private fun setSingleton(
        n: String,
        value: Any?,
    ) {
        runCatching { field(n).set(null, value) }
    }
}
