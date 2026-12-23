package com.purrmodoro.app.core.platform.android

import android.app.Notification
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
import androidx.core.content.ContextCompat
import com.purrmodoro.app.MainActivity
import com.purrmodoro.app.PurrmodoroApp
import com.purrmodoro.app.R
import com.purrmodoro.app.core.platform.BackgroundTimerDriver
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.common.TimerFormatter
import com.purrmodoro.app.domain.model.SessionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Android specialUse Foreground Service that maintains a live countdown notification
 * computed from [endEpochMs] via [ClockProvider].
 */
class TimerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val notificationManager: NotificationManager by lazy {
        getSystemService(NotificationManager::class.java)
    }

    private val clockProvider: ClockProvider by lazy {
        (application as? PurrmodoroApp)?.container?.clockProvider ?: SystemClockProvider()
    }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START, ACTION_RESUME -> {
                val endEpochMs = intent.getLongExtra(EXTRA_END_EPOCH_MS, clockProvider.nowEpochMs())
                val sessionMode = intent.getStringExtra(EXTRA_SESSION_MODE) ?: SessionMode.FOCUS.name
                val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                handleRunning(endEpochMs, sessionMode, taskTitle)
                return START_REDELIVER_INTENT
            }

            ACTION_PAUSE -> {
                val remainingMs = intent.getLongExtra(EXTRA_REMAINING_MS, 0L).coerceAtLeast(0L)
                val sessionMode = intent.getStringExtra(EXTRA_SESSION_MODE) ?: SessionMode.FOCUS.name
                val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                handlePaused(remainingMs, sessionMode, taskTitle)
                return START_REDELIVER_INTENT
            }

            ACTION_STOP, null -> {
                stopTimerService()
                return START_NOT_STICKY
            }

            else -> {
                stopTimerService()
                return START_NOT_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        tickerJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleRunning(endEpochMs: Long, sessionMode: String, taskTitle: String?) {
        tickerJob?.cancel()

        val initialRemainingMs = (endEpochMs - clockProvider.nowEpochMs()).coerceAtLeast(0L)
        val started = startForegroundCompat(
            buildNotification(
                isPaused = false,
                remainingMs = initialRemainingMs,
                sessionMode = sessionMode,
                taskTitle = taskTitle
            )
        )
        if (!started || initialRemainingMs == 0L) {
            return
        }

        tickerJob = serviceScope.launch {
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                val remainingMs = (endEpochMs - clockProvider.nowEpochMs()).coerceAtLeast(0L)
                notificationManager.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        isPaused = false,
                        remainingMs = remainingMs,
                        sessionMode = sessionMode,
                        taskTitle = taskTitle
                    )
                )
                if (remainingMs == 0L) {
                    break
                }
            }
        }
    }

    private fun handlePaused(remainingMs: Long, sessionMode: String, taskTitle: String?) {
        tickerJob?.cancel()
        tickerJob = null
        startForegroundCompat(
            buildNotification(
                isPaused = true,
                remainingMs = remainingMs,
                sessionMode = sessionMode,
                taskTitle = taskTitle
            )
        )
    }

    private fun stopTimerService() {
        tickerJob?.cancel()
        tickerJob = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundServiceType)
            true
        } catch (_: IllegalStateException) {
            stopSelf()
            false
        }
    }

    private fun buildNotification(
        isPaused: Boolean,
        remainingMs: Long,
        sessionMode: String,
        taskTitle: String?
    ): Notification {
        val isBreak = sessionMode == SessionMode.BREAK.name
        val modeLabel = if (isBreak) "Break" else "Focus"
        val formattedTime = formatCountdown(remainingMs)

        val title = when {
            isPaused -> "$modeLabel Paused · $formattedTime"
            remainingMs == 0L -> "$modeLabel Finished · 00:00"
            else -> "$modeLabel · $formattedTime"
        }

        val contentText = when {
            !isPaused && remainingMs == 0L -> if (isBreak) "Tap to return" else "Tap to claim rewards"
            !taskTitle.isNullOrBlank() -> taskTitle
            isPaused -> "Session paused"
            isBreak -> "Rest and recharge"
            else -> "Stay focused with your companion"
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_FOCUS_SESSION, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "purrmodoro_timer_channel"
        const val CHANNEL_NAME = "Purrmodoro Timer"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.purrmodoro.app.timer.ACTION_START"
        const val ACTION_PAUSE = "com.purrmodoro.app.timer.ACTION_PAUSE"
        const val ACTION_RESUME = "com.purrmodoro.app.timer.ACTION_RESUME"
        const val ACTION_STOP = "com.purrmodoro.app.timer.ACTION_STOP"

        const val EXTRA_END_EPOCH_MS = "com.purrmodoro.app.timer.EXTRA_END_EPOCH_MS"
        const val EXTRA_REMAINING_MS = "com.purrmodoro.app.timer.EXTRA_REMAINING_MS"
        const val EXTRA_SESSION_MODE = "com.purrmodoro.app.timer.EXTRA_SESSION_MODE"
        const val EXTRA_TASK_TITLE = "com.purrmodoro.app.timer.EXTRA_TASK_TITLE"
        const val EXTRA_OPEN_FOCUS_SESSION = "com.purrmodoro.app.extra.OPEN_FOCUS_SESSION"

        private const val TICK_INTERVAL_MS = 1_000L

        internal fun formatCountdown(remainingMs: Long): String {
            return TimerFormatter.formatMillis(remainingMs)
        }
    }
}

/**
 * Android implementation of [BackgroundTimerDriver] backed by [TimerForegroundService].
 */
class AndroidBackgroundTimerDriver(context: Context) : BackgroundTimerDriver {

    private val appContext = context.applicationContext

    override fun start(endEpochMs: Long, sessionMode: String, taskTitle: String?) {
        val intent = Intent(appContext, TimerForegroundService::class.java).apply {
            action = TimerForegroundService.ACTION_START
            putExtra(TimerForegroundService.EXTRA_END_EPOCH_MS, endEpochMs)
            putExtra(TimerForegroundService.EXTRA_SESSION_MODE, sessionMode)
            putExtra(TimerForegroundService.EXTRA_TASK_TITLE, taskTitle)
        }
        startForegroundServiceSafely(intent)
    }

    override fun pause(remainingMs: Long, sessionMode: String, taskTitle: String?) {
        val intent = Intent(appContext, TimerForegroundService::class.java).apply {
            action = TimerForegroundService.ACTION_PAUSE
            putExtra(TimerForegroundService.EXTRA_REMAINING_MS, remainingMs.coerceAtLeast(0L))
            putExtra(TimerForegroundService.EXTRA_SESSION_MODE, sessionMode)
            putExtra(TimerForegroundService.EXTRA_TASK_TITLE, taskTitle)
        }
        startForegroundServiceSafely(intent)
    }

    override fun resume(endEpochMs: Long, sessionMode: String, taskTitle: String?) {
        val intent = Intent(appContext, TimerForegroundService::class.java).apply {
            action = TimerForegroundService.ACTION_RESUME
            putExtra(TimerForegroundService.EXTRA_END_EPOCH_MS, endEpochMs)
            putExtra(TimerForegroundService.EXTRA_SESSION_MODE, sessionMode)
            putExtra(TimerForegroundService.EXTRA_TASK_TITLE, taskTitle)
        }
        startForegroundServiceSafely(intent)
    }

    override fun stop() {
        appContext.stopService(Intent(appContext, TimerForegroundService::class.java))
    }

    private fun startForegroundServiceSafely(intent: Intent) {
        try {
            ContextCompat.startForegroundService(appContext, intent)
        } catch (_: IllegalStateException) {
            // Android 12+ may throw ForegroundServiceStartNotAllowedException when triggered from background.
        }
    }
}
