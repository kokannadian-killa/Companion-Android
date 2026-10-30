package com.kokannadian.companion.app.overlay

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.avatar.OverlaySpriteSets
import com.kokannadian.companion.core.overlay.OverlayHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.io.File

/** Follow-ups to #56: hidden notice + Stop, no recording in the overlay, push-to-talk fallback, avatar-set lookup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class OverlayFollowupsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var controller: ServiceController<OverlayService>? = null

    @Before fun allowReceivers() = allowNotExportedReceivers(app) // API < 33: see ApiLevelCompat.kt

    // Daytime: at 23:00-06:00 she'd rest in SLEEPY_OVERLAY (OverlayClockTest covers the night window).
    @Before fun pinDaytime() = pinAvatarClock(10)

    @After fun tearDown() {
        unpinAvatarClock()
        runCatching { controller?.destroy() }
        OverlayHooks.voice = null
        OverlayHooks.reportVisible(false)
    }

    private fun start(): OverlayService {
        ShadowSettings.setCanDrawOverlays(true)
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        shadowOf(Looper.getMainLooper()).idle()
        return c.get()
    }

    private fun command(
        s: OverlayService,
        action: String,
    ) {
        s.onStartCommand(Intent(app, OverlayService::class.java).setAction(action), 0, 1)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun title(n: android.app.Notification) = n.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString()

    private fun text(n: android.app.Notification) = n.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString()

    // ---- 1) hidden notice + Stop ----

    @Test fun hiddenNotificationSaysPlainlyMayaIsHiddenButStillRunningWithShowAndStop() {
        val n = OverlayService.buildNotification(app, "Maya", hidden = true)
        assertEquals("Maya is hidden but still running. Tap Show to bring Maya back or Stop to end.", text(n))
        assertEquals(
            "Maya is hidden but still running. Tap Show to bring Maya back or Stop to end.",
            n.extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT).toString(),
        )
        assertEquals("Maya is hidden", title(n))
        assertEquals(listOf("Show", "Stop"), n.actions.map { it.title.toString() })
        n.actions.forEach { assertTrue(it.title.toString(), it.actionIntent.createdImmutable) }
        assertTrue(n.contentIntent.createdImmutable)
        assertTrue(n.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
    }

    @Test fun hiddenNotificationUsesTheSelectedCompanionsName() {
        val n = OverlayService.buildNotification(app, "Juno", hidden = true)
        assertEquals("Juno is hidden but still running. Tap Show to bring Juno back or Stop to end.", text(n))
    }

    @Test fun visibleNotificationHasHideAndStop() {
        val n = OverlayService.buildNotification(app, "Juno", hidden = false)
        assertEquals("Juno is on your home screen", title(n))
        assertEquals("Tap to chat. Hide or stop any time.", text(n)) // no "her": Kai and Rowan get this notice too
        assertEquals(listOf("Hide", "Stop"), n.actions.map { it.title.toString() })
        n.actions.forEach { assertTrue(it.actionIntent.createdImmutable) }
    }

    @Test fun hideKeepsTheServiceRunningAndUpdatesTheNotice() {
        val s = start()
        command(s, OverlayService.ACTION_HIDE)
        assertFalse(shadowOf(s).isStoppedBySelf)
        assertFalse(shadowOf(s).isForegroundStopped)
        val n = shadowOf(s).lastForegroundNotification!!
        val name = ChatSession.get(app).companionName.value
        assertEquals("$name is hidden but still running. Tap Show to bring $name back or Stop to end.", text(n))
        assertEquals(listOf("Show", "Stop"), n.actions.map { it.title.toString() })
        command(s, OverlayService.ACTION_SHOW)
        assertEquals(listOf("Hide", "Stop"), shadowOf(s).lastForegroundNotification!!.actions.map { it.title.toString() })
    }

    @Test fun stopFromTheHiddenNoticeStopsTheService() {
        val s = start()
        command(s, OverlayService.ACTION_HIDE)
        command(s, OverlayService.ACTION_STOP)
        assertTrue(shadowOf(s).isStoppedBySelf)
    }

    // ---- Stop turns the switch off and keeps it off ----

    private fun switchedOn(): OverlayPrefs = OverlayPrefs(app).apply { enabled = true }

    @Test fun stopFromTheNotificationTurnsTheSwitchOffAndPersistsIt() {
        val prefs = switchedOn()
        val s = start()
        command(s, OverlayService.ACTION_STOP)
        assertFalse(prefs.enabled)
        assertFalse(OverlayPrefs(app).enabled) // a fresh read: persisted, not just in memory
        val ctl = OverlayController(app, canDraw = { true }, service = CountingStarter())
        assertFalse(ctl.isOn())
    }

    @Test fun afterStopOpeningTheAppDoesNotBringHerBack() {
        switchedOn()
        val s = start()
        command(s, OverlayService.ACTION_STOP)
        val starter = CountingStarter()
        OverlayController(app, canDraw = { true }, service = starter).onAppOpened()
        assertEquals(0, starter.starts)
    }

    @Test fun stopFromTheMenuOrTheDismissTargetAlsoTurnsTheSwitchOff() {
        val prefs = switchedOn()
        val s = start()
        val b = s.machineForTest.bounds
        // Drag her onto the × target: same Stop as the menu's (both call stopMaya).
        s.routerForTest.dispatch(OverlayGesture.DragStart(100f, 100f))
        s.routerForTest.dispatch(OverlayGesture.DragEnd(b.screenW / 2f, b.floorY - 56 * app.resources.displayMetrics.density * 1.5f, false))
        assertTrue(shadowOf(s).isStoppedBySelf)
        assertFalse(prefs.enabled)
    }

    @Test fun stopBeforeTheServiceIsReadyStillTurnsTheSwitchOff() {
        val prefs = switchedOn()
        ShadowSettings.setCanDrawOverlays(false) // onCreate bails out before building her
        val c = Robolectric.buildService(OverlayService::class.java).create()
        controller = c
        c.get().onStartCommand(Intent(app, OverlayService::class.java).setAction(OverlayService.ACTION_STOP), 0, 1)
        assertFalse(prefs.enabled)
    }

    @Test fun hideDoesNotTouchTheSwitch() {
        val prefs = switchedOn()
        val s = start()
        command(s, OverlayService.ACTION_HIDE)
        assertTrue(prefs.enabled)
    }

    @Test fun userCanTurnHerBackOnAfterStop() {
        switchedOn()
        val s = start()
        command(s, OverlayService.ACTION_STOP)
        val starter = CountingStarter()
        val ctl = OverlayController(app, canDraw = { true }, service = starter)
        assertEquals(OverlayController.Result.Started, ctl.setEnabled(true))
        assertTrue(OverlayPrefs(app).enabled)
        assertEquals(1, starter.starts)
    }

    private class CountingStarter : OverlayServiceStarter {
        var starts = 0

        override fun start() {
            starts++
        }

        override fun stop() = Unit
    }

    // ---- a) the overlay never records audio ----

    @Config(sdk = [34]) // FOREGROUND_SERVICE_TYPE_SPECIAL_USE is API 34
    @Test
    fun overlayServiceIsSpecialUseOnlyWithNoMicrophoneType() {
        val info = app.packageManager.getServiceInfo(ComponentName(app, OverlayService::class.java), 0)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, info.foregroundServiceType)
        assertEquals(0, info.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        assertFalse(info.exported)
    }

    @Test fun appNeverRequestsAMicrophoneOrCameraForegroundService() {
        @Suppress("DEPRECATION")
        val requested =
            app.packageManager
                .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions
                .orEmpty()
        assertFalse(requested.contains("android.permission.FOREGROUND_SERVICE_MICROPHONE"))
        assertFalse(requested.contains("android.permission.FOREGROUND_SERVICE_CAMERA"))
        assertTrue(requested.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
    }

    @Test fun appRequestsItsDynamicReceiverNotExportedPermission() {
        // allowNotExportedReceivers (ApiLevelCompat.kt) grants this unconditionally below 33; this pins that the merged
        // manifest really requests it, so the grant can't hide it going missing.
        @Suppress("DEPRECATION")
        val requested =
            app.packageManager
                .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions
                .orEmpty()
        assertTrue(requested.toList().toString(), "${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" in requested)
    }

    @Test fun overlaySourcesUseNoRecordingApis() {
        // The overlay service's own package only (app/.../overlay/*.kt, not Voice's overlay/voice/ push-to-talk screen,
        // which is where recording belongs) plus :core's overlay hooks. Gradle runs unit tests from the module dir (app/).
        val dirs =
            listOf(
                File("src/main/kotlin/com/kokannadian/companion/app/overlay"),
                File("../core/src/main/kotlin/com/kokannadian/companion/core/overlay"),
            )
        val forbidden = listOf("AudioRecord", "SpeechRecognizer", "MediaRecorder", "RECORD_AUDIO", "FOREGROUND_SERVICE_TYPE_MICROPHONE")
        val scannedNames = mutableListOf<String>()
        dirs.forEach { dir ->
            assertTrue("missing $dir", dir.isDirectory)
            dir.listFiles().orEmpty().filter { it.isFile && it.extension == "kt" }.forEach { f ->
                scannedNames += f.name
                val code = f.readLines().filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("//") }.joinToString("\n")
                forbidden.forEach { word -> assertFalse("${f.name} uses $word", code.contains(word)) }
            }
        }
        assertTrue("OverlayService.kt must be scanned", "OverlayService.kt" in scannedNames)
        assertTrue("OverlayGestures.kt must be scanned", "OverlayGestures.kt" in scannedNames)
        assertTrue("OverlayHooks.kt must be scanned", "OverlayHooks.kt" in scannedNames)
        assertFalse("Voice's push-to-talk screen is out of scope", "PushToTalkActivity.kt" in scannedNames)
    }

    // ---- a) push-to-talk fallback when no voice hook is set ----

    @Test fun pushToTalkIntentIsThisPackageAsANewTask() {
        val i = OverlayService.pushToTalkIntent(app)
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, i.action)
        assertEquals(app.packageName, i.`package`)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    private val pushToTalkActivity = ComponentName(app, "com.kokannadian.companion.app.overlay.voice.PushToTalkActivity")

    /** The package manager as it was before Voice's screen shipped: nothing handles ACTION_PUSH_TO_TALK. */
    private fun removePushToTalkScreen() {
        shadowOf(app.packageManager).removeActivity(pushToTalkActivity)
        assertNull(app.packageManager.resolveActivity(OverlayService.pushToTalkIntent(app), 0))
    }

    @Test fun pushToTalkResolvesToVoicesPushToTalkActivity() {
        val ri = app.packageManager.resolveActivity(OverlayService.pushToTalkIntent(app), PackageManager.MATCH_DEFAULT_ONLY)
        assertEquals("com.kokannadian.companion.app.overlay.voice.PushToTalkActivity", ri!!.activityInfo.name)
        assertEquals(app.packageName, ri.activityInfo.packageName)
        assertFalse(ri.activityInfo.exported)
    }

    @Test fun pushToTalkDoesNothingWhenNoScreenResolves() {
        var started: Intent? = null
        removePushToTalkScreen()
        assertFalse(OverlayService.startPushToTalk(app) { started = it })
        assertNull(started)
    }

    /** Which activity [intent] would open in this app (the real merged manifest under Robolectric). */
    private fun resolvedComponent(intent: Intent): ComponentName? =
        app.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.let {
            ComponentName(it.packageName, it.name)
        }

    @Test fun pushToTalkStartsVoicesScreen() {
        var started: Intent? = null
        assertTrue(OverlayService.startPushToTalk(app) { started = it })
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, started!!.action)
        assertTrue(started!!.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertEquals(pushToTalkActivity, resolvedComponent(started!!))
    }

    private fun longPress(s: OverlayService) {
        s.routerForTest.dispatch(OverlayGesture.LongPressStart)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun serviceLongPressOpensPushToTalkWithNoHook() {
        val s = start()
        shadowOf(app).clearNextStartedActivities()
        longPress(s) // fires at 450 ms: the screen opens now, not on release
        val i = shadowOf(app).nextStartedActivity
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, i.action)
        assertEquals(pushToTalkActivity, resolvedComponent(i))
        assertEquals(app.packageName, i.`package`)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        s.routerForTest.dispatch(OverlayGesture.LongPressEnd)
        assertNull(shadowOf(app).nextStartedActivity) // once per press
    }

    @Test fun serviceLongPressOpensPushToTalkEvenWithAHookAndStillCallsTheHook() {
        val calls = mutableListOf<String>()
        OverlayHooks.voice =
            object : com.kokannadian.companion.core.overlay.OverlayVoiceHook {
                override fun onLongPressStart(anchor: com.kokannadian.companion.core.overlay.OverlayAnchor) {
                    calls += "start"
                }

                override fun onLongPressEnd() {
                    calls += "end"
                }

                override fun onCancel() {
                    calls += "cancel"
                }
            }
        val s = start()
        shadowOf(app).clearNextStartedActivities()
        longPress(s)
        assertEquals(pushToTalkActivity, resolvedComponent(shadowOf(app).nextStartedActivity))
        s.routerForTest.dispatch(OverlayGesture.LongPressEnd)
        assertEquals(listOf("start", "end"), calls)
    }

    @Test fun serviceLongPressWithNoScreenShowsVoiceNotReadyAndDoesNotCrash() {
        removePushToTalkScreen()
        val s = start()
        shadowOf(app).clearNextStartedActivities()
        longPress(s)
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals("Voice chat isn't ready yet", app.getString(com.kokannadian.companion.R.string.overlay_voice_not_ready))
        assertEquals("Voice chat isn't ready yet", s.lastBubbleTextForTest)
        s.routerForTest.dispatch(OverlayGesture.LongPressEnd)
    }

    @Test fun pushToTalkActionValueIsFixedForCompanionVoice() {
        assertEquals("com.kokannadian.companion.action.PUSH_TO_TALK", OverlayHooks.ACTION_PUSH_TO_TALK)
        // Voice's screen still has its own copy until it switches to OverlayHooks; the two must never drift.
        assertEquals(
            OverlayHooks.ACTION_PUSH_TO_TALK,
            com.kokannadian.companion.app.overlay.voice.PushToTalkActivity.ACTION_PUSH_TO_TALK,
        )
    }

    // ---- 2) avatar-set lookup ----

    @Test fun overlayDrawsTheSelectedCompanionsSet() {
        val s = start()
        val id =
            ChatSession
                .get(app)
                .active.value.profile.id
        assertSame(OverlaySpriteSets.forCompanion(id), s.machineForTest.sprites)
        assertSame(OverlaySpriteSets.MAYA, s.machineForTest.sprites) // only Maya's art ships today
    }
}
