package com.kokannadian.companion.voice.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.kokannadian.companion.voice.MicForeground
import com.kokannadian.companion.voice.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * UNUSED and NOT declared in any manifest since the design change "the overlay never opens the mic" (only the
 * overlay's specialUse FGS remains). Candidate to delete, waiting for Ko's yes.
 *
 * The `microphone` foreground service that runs only while overlay push-to-talk is listening (no hotword, no
 * always-listening). It shows "Maya is listening" with a Stop action and does nothing else: the recognizer runs in
 * [com.kokannadian.companion.voice.VoiceController]. Started and stopped by [PushToTalkForeground].
 *
 * It is started with a plain `startService` and calls `startForeground` itself, so a refusal (Android 14+ throws
 * `SecurityException` for a while-in-use mic started from the background; 12+ can throw
 * `ForegroundServiceStartNotAllowedException`) is caught here and reported as [Status.REFUSED] instead of crashing.
 */
class PushToTalkService : Service() {
    enum class Status { STOPPED, STARTING, RUNNING, REFUSED }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopRequestsFlow.tryEmit(Unit)
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }
        statusFlow.value =
            try {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), foregroundType())
                Status.RUNNING
            } catch (e: SecurityException) {
                Status.REFUSED
            } catch (e: IllegalStateException) {
                // ForegroundServiceStartNotAllowedException
                Status.REFUSED
            }
        if (statusFlow.value == Status.REFUSED) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (statusFlow.value != Status.REFUSED) statusFlow.value = Status.STOPPED
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification() =
        NotificationCompat
            .Builder(this, ensureChannel(this))
            .setSmallIcon(R.drawable.ic_voice_listening)
            .setContentTitle(LISTENING_TITLE)
            .setContentText(LISTENING_TEXT)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, STOP_LABEL, stopIntent(this))
            .build()

    companion object {
        const val ACTION_STOP = "com.kokannadian.companion.voice.action.STOP_LISTENING"
        const val CHANNEL_ID = "push_to_talk"
        const val NOTIFICATION_ID = 4107
        const val LISTENING_TITLE = "Maya is listening"
        const val LISTENING_TEXT = "Let go of Maya when you're done talking."
        const val STOP_LABEL = "Stop"
        private const val CHANNEL_NAME = "Listening (push-to-talk)"

        private val statusFlow = MutableStateFlow(Status.STOPPED)
        private val stopRequestsFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        /** In-process status of the service (same process as the overlay). */
        val status: StateFlow<Status> = statusFlow.asStateFlow()

        /** Emits when the user taps Stop on the notification. */
        val stopRequests: SharedFlow<Unit> = stopRequestsFlow.asSharedFlow()

        internal fun markStarting() {
            statusFlow.value = Status.STARTING
        }

        internal fun markRefused() {
            statusFlow.value = Status.REFUSED
        }

        fun intent(context: Context): Intent = Intent(context, PushToTalkService::class.java)

        private fun foregroundType(): Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0

        private fun stopIntent(context: Context): PendingIntent =
            PendingIntent.getService(
                context,
                0,
                intent(context).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private fun ensureChannel(context: Context): String {
            val manager = context.getSystemService(NotificationManager::class.java) // minSdk 26: channels always exist
            if (manager?.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW)
                channel.description = "Shown only while Maya listens after you long-press her."
                channel.setShowBadge(false)
                manager?.createNotificationChannel(channel)
            }
            return CHANNEL_ID
        }
    }
}

/** [MicForeground] backed by [PushToTalkService]. */
class PushToTalkForeground(
    context: Context,
    private val startTimeoutMillis: Long = START_TIMEOUT_MILLIS,
) : MicForeground {
    private val app = context.applicationContext
    private var running = false

    override suspend fun start(): Boolean {
        PushToTalkService.markStarting()
        try {
            app.startService(PushToTalkService.intent(app))
        } catch (e: IllegalStateException) {
            // background start not allowed
            PushToTalkService.markRefused()
            return false
        } catch (e: SecurityException) {
            PushToTalkService.markRefused()
            return false
        }
        val result =
            withTimeoutOrNull(startTimeoutMillis) {
                PushToTalkService.status.first { it != PushToTalkService.Status.STARTING }
            }
        running = result == PushToTalkService.Status.RUNNING
        if (!running) stop()
        return running
    }

    override fun stop() {
        running = false
        app.stopService(PushToTalkService.intent(app))
    }

    override val stopRequests: Flow<Unit> get() = PushToTalkService.stopRequests

    companion object {
        const val START_TIMEOUT_MILLIS = 2_000L
    }
}
