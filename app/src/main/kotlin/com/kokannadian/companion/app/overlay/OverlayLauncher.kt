package com.kokannadian.companion.app.overlay

import android.app.ActivityOptions
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.kokannadian.companion.R
import com.kokannadian.companion.actions.R as ActionsR

/**
 * Opens the app's own screens (the chat, push-to-talk) from [OverlayService] under the Android 14 and 15
 * background-activity-launch (BAL) rules, and never leaves a tap on Maya without a way forward.
 *
 * - **Direct start.** The service calls startActivity from the touch on her overlay window. It is allowed because the
 *   app holds SYSTEM_ALERT_WINDOW; on Android 15 that exemption only counts while an overlay window is visible, so
 *   with her hidden it goes straight to the fallback rather than being blocked.
 * - **Blocked.** A throw (SecurityException, ActivityNotFoundException, ...) falls back at once. A silent block
 *   (Android only logs "Background activity launch blocked") is caught by a watchdog: if no activity of this app
 *   reaches STARTED ([ProcessLifecycleOwner]) within [WATCHDOG_MS], it falls back.
 * - **Fallback.** A "Tap to open" notification on [CHANNEL_ID] whose tap opens the same screen (a notification tap
 *   is a user action, so it is always allowed). Immutable PendingIntent; on Android 14+ the creator opts in to BAL
 *   for it. **Never a full-screen intent** (Android 14 limits USE_FULL_SCREEN_INTENT to calls and alarms). It is
 *   cancelled as soon as the app comes to the foreground. With notifications off, a tappable bubble by Maya
 *   ([bubble]) retries the start from that new tap.
 *
 * Main thread only.
 */
internal class OverlayLauncher(
    private val context: Context,
    /** Shows a tappable bubble by Maya that calls `onTap`; false if she isn't on screen. */
    private val bubble: (text: String, onTap: () -> Unit) -> Boolean,
    private val start: (Intent) -> Unit = { context.startActivity(it) },
    private val lifecycle: () -> Lifecycle = { ProcessLifecycleOwner.get().lifecycle },
    private val canDrawOverlays: () -> Boolean = { Settings.canDrawOverlays(context) },
    private val sdk: Int = Build.VERSION.SDK_INT,
    private val handler: Handler = Handler(Looper.getMainLooper()),
) {
    enum class Target(
        @StringRes val title: Int,
        val notificationId: Int,
    ) {
        CHAT(R.string.overlay_open_chat_title, 4202),
        VOICE(R.string.overlay_open_voice_title, 4203),
    }

    enum class Outcome {
        /** Started (the app was already in front, or the watchdog is checking it really opened). */
        STARTED,

        /** Couldn't start: "Tap to open" notification posted. */
        NOTIFICATION,

        /** Couldn't start and notifications are off: tappable bubble shown. */
        BUBBLE,

        /** Couldn't start and there was nowhere to say so. */
        NONE,
    }

    private var watchdog: Runnable? = null
    private var observer: LifecycleEventObserver? = null

    /** The last fallback and why it happened (tests; the app sources don't log). */
    @VisibleForTesting internal var lastFallback: Outcome? = null

    @VisibleForTesting internal var lastFallbackReason: String? = null

    /** Start [intent] (an activity of this app, NEW_TASK) for [target]; [overlayVisible] = Maya is on screen now. */
    fun launch(
        intent: Intent,
        target: Target,
        overlayVisible: Boolean,
    ): Outcome {
        disarm()
        if (!canDrawOverlays() || (sdk >= Build.VERSION_CODES.VANILLA_ICE_CREAM && !overlayVisible)) {
            return fallback(intent, target, "no visible overlay window (sdk $sdk)")
        }
        try {
            start(intent)
        } catch (e: RuntimeException) {
            return fallback(intent, target, "start threw ${e.javaClass.simpleName}")
        }
        val lc = lifecycle()
        if (lc.currentState.isAtLeast(Lifecycle.State.STARTED)) return Outcome.STARTED
        watchForStart(lc)
        val w =
            Runnable {
                watchdog = null
                stopWatching()
                fallback(intent, target, "no activity started in ${WATCHDOG_MS}ms")
            }
        watchdog = w
        handler.postDelayed(w, WATCHDOG_MS)
        return Outcome.STARTED
    }

    /** Drop the watchdog and listener (service destroyed). */
    fun release() {
        disarm()
    }

    private fun disarm() {
        watchdog?.let(handler::removeCallbacks)
        watchdog = null
        stopWatching()
    }

    /** ON_START of any activity of this app: it opened (cancel the watchdog) and any "Tap to open" is stale. */
    private fun watchForStart(lc: Lifecycle) {
        stopWatching()
        val o =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    watchdog?.let(handler::removeCallbacks)
                    watchdog = null
                    cancelNotifications()
                    stopWatching()
                }
            }
        observer = o
        lc.addObserver(o)
    }

    private fun stopWatching() {
        val o = observer ?: return
        observer = null
        lifecycle().removeObserver(o)
    }

    private fun fallback(
        intent: Intent,
        target: Target,
        why: String,
    ): Outcome {
        lastFallbackReason = why
        val nm = NotificationManagerCompat.from(context)
        val outcome =
            if (notificationsAllowed(nm)) {
                createChannel(context)
                try {
                    nm.notify(target.notificationId, buildNotification(context, intent, target))
                    watchForStart(lifecycle())
                    Outcome.NOTIFICATION
                } catch (e: SecurityException) {
                    bubbleOrNone(intent, target)
                }
            } else {
                bubbleOrNone(intent, target)
            }
        lastFallback = outcome
        return outcome
    }

    private fun bubbleOrNone(
        intent: Intent,
        target: Target,
    ): Outcome =
        if (bubble(context.getString(R.string.overlay_open_bubble)) { launch(intent, target, overlayVisible = true) }) {
            Outcome.BUBBLE
        } else {
            Outcome.NONE
        }

    private fun notificationsAllowed(nm: NotificationManagerCompat): Boolean {
        if (!nm.areNotificationsEnabled()) return false
        val ch = nm.getNotificationChannel(CHANNEL_ID) ?: return true // created on first use
        return ch.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun cancelNotifications() {
        val nm = NotificationManagerCompat.from(context)
        Target.entries.forEach { nm.cancel(it.notificationId) }
    }

    companion object {
        const val CHANNEL_ID = "maya_open"

        /** How long an activity of this app gets to reach STARTED before the start counts as blocked. */
        const val WATCHDOG_MS = 3_000L

        /** A stale "Tap to open" goes away on its own. */
        const val NOTIFICATION_TIMEOUT_MS = 60_000L

        internal fun createChannel(context: Context) {
            val ch =
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.overlay_open_channel_name),
                    NotificationManager.IMPORTANCE_HIGH, // heads-up, so the tap is right there; still no full-screen
                ).apply {
                    description = context.getString(R.string.overlay_open_channel_description)
                    setShowBadge(false)
                }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        /**
         * Android 14+: the creator (this app) explicitly opts in to the tap's activity start (14 added the call; from
         * 15 a creator that doesn't opt in no longer lends its privileges). Null below 14.
         */
        @Suppress("DEPRECATION") // MODE_BACKGROUND_ACTIVITY_START_ALLOWED: on 36 it means "allowed while visible"
        internal fun creatorOptions(): Bundle? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ActivityOptions
                    .makeBasic()
                    .setPendingIntentCreatorBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
            } else {
                null
            }

        internal fun contentIntent(
            context: Context,
            intent: Intent,
            target: Target,
        ): PendingIntent =
            PendingIntent.getActivity(
                context,
                target.notificationId,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                creatorOptions(),
            )

        internal fun buildNotification(
            context: Context,
            intent: Intent,
            target: Target,
        ) = NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(ActionsR.drawable.ic_stat_companion)
            .setContentTitle(context.getString(target.title))
            .setContentText(context.getString(R.string.overlay_open_text))
            .setContentIntent(contentIntent(context, intent, target))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(NOTIFICATION_TIMEOUT_MS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
    }
}
