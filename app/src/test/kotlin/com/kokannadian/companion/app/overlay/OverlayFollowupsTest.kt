package com.kokannadian.companion.app.overlay

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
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
@Config(sdk = [34])
class OverlayFollowupsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var controller: ServiceController<OverlayService>? = null

    @After fun tearDown() {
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
        assertEquals("Maya is hidden but still running", title(n))
        assertTrue(text(n).contains("Stop"))
        assertEquals(listOf("Show", "Stop"), n.actions.map { it.title.toString() })
        n.actions.forEach { assertTrue(it.title.toString(), it.actionIntent.isImmutable) }
        assertTrue(n.contentIntent.isImmutable)
        assertTrue(n.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
    }

    @Test fun visibleNotificationHasHideAndStop() {
        val n = OverlayService.buildNotification(app, "Juno", hidden = false)
        assertEquals("Juno is on your home screen", title(n))
        assertEquals(listOf("Hide", "Stop"), n.actions.map { it.title.toString() })
        n.actions.forEach { assertTrue(it.actionIntent.isImmutable) }
    }

    @Test fun hideKeepsTheServiceRunningAndUpdatesTheNotice() {
        val s = start()
        command(s, OverlayService.ACTION_HIDE)
        assertFalse(shadowOf(s).isStoppedBySelf)
        assertFalse(shadowOf(s).isForegroundStopped)
        val n = shadowOf(s).lastForegroundNotification!!
        assertTrue(title(n).endsWith("is hidden but still running"))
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

    // ---- a) the overlay never records audio ----

    @Test fun overlayServiceIsSpecialUseOnlyWithNoMicrophoneType() {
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

    @Test fun overlaySourcesUseNoRecordingApis() {
        // Gradle runs unit tests from the module dir (app/).
        val dirs =
            listOf(
                File("src/main/kotlin/com/kokannadian/companion/app/overlay"),
                File("../core/src/main/kotlin/com/kokannadian/companion/core/overlay"),
            )
        val forbidden = listOf("AudioRecord", "SpeechRecognizer", "MediaRecorder", "RECORD_AUDIO", "FOREGROUND_SERVICE_TYPE_MICROPHONE")
        var scanned = 0
        dirs.forEach { dir ->
            assertTrue("missing $dir", dir.isDirectory)
            dir.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
                scanned++
                val code = f.readLines().filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("//") }.joinToString("\n")
                forbidden.forEach { word -> assertFalse("${f.name} uses $word", code.contains(word)) }
            }
        }
        assertTrue(scanned >= 5)
    }

    // ---- a) push-to-talk fallback when no voice hook is set ----

    @Test fun pushToTalkIntentIsThisPackageAsANewTask() {
        val i = OverlayService.pushToTalkIntent(app)
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, i.action)
        assertEquals(app.packageName, i.`package`)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun pushToTalkDoesNothingUntilVoiceShipsTheScreen() {
        var started: Intent? = null
        assertFalse(OverlayService.startPushToTalk(app) { started = it })
        assertNull(started)
    }

    private fun registerPushToTalkScreen() {
        val ri =
            ResolveInfo().apply {
                activityInfo =
                    ActivityInfo().apply {
                        packageName = app.packageName
                        name = "com.kokannadian.companion.voice.PushToTalkActivity"
                        applicationInfo = app.applicationInfo
                    }
            }
        shadowOf(app.packageManager).addResolveInfoForIntent(OverlayService.pushToTalkIntent(app), ri)
    }

    @Test fun pushToTalkStartsTheScreenWhenItExists() {
        registerPushToTalkScreen()
        var started: Intent? = null
        assertTrue(OverlayService.startPushToTalk(app) { started = it })
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, started!!.action)
        assertTrue(started!!.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun serviceLongPressWithNoHookOpensPushToTalk() {
        registerPushToTalkScreen()
        val s = start()
        shadowOf(app).clearNextStartedActivities()
        s.routerForTest.dispatch(OverlayGesture.LongPressStart)
        s.routerForTest.dispatch(OverlayGesture.LongPressEnd)
        val i = shadowOf(app).nextStartedActivity
        assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, i.action)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun serviceLongPressWithNoHookAndNoScreenDoesNotCrash() {
        val s = start()
        shadowOf(app).clearNextStartedActivities()
        s.routerForTest.dispatch(OverlayGesture.LongPressStart)
        s.routerForTest.dispatch(OverlayGesture.LongPressEnd)
        assertNull(shadowOf(app).nextStartedActivity)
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
