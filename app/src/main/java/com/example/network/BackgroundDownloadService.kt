package com.example.network

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.data.AudioFileImporter
import com.example.data.LibraryRepository
import com.example.data.local.TewwDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground Service (`dataSync`) that keeps chunked audio downloads alive in the background
 * with live progress notifications (percentage, downloaded MB / total MB, Pause / Resume / Cancel).
 */
class BackgroundDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isForegroundStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        DownloadNotificationHelper.ensureChannels(this)
        val engine = DownloadManagerEngine.getInstance(applicationContext)
        serviceScope.launch {
            engine.foregroundState.collectLatest { state ->
                if (!state.hasActiveOrPaused) {
                    if (isForegroundStarted) {
                        ServiceCompat.stopForeground(this@BackgroundDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        isForegroundStarted = false
                    }
                    stopSelf()
                } else {
                    val notification = DownloadNotificationHelper.buildDownloadProgressNotification(
                        context = this@BackgroundDownloadService,
                        title = state.currentTitle.ifBlank { "Downloading audio" },
                        subtitle = state.subtitle,
                        downloadedBytes = state.downloadedBytes,
                        totalBytes = state.totalBytes,
                        isPaused = state.allPaused,
                        activeCount = state.activeCount
                    )
                    if (!isForegroundStarted) {
                        startForegroundCompat(notification)
                        isForegroundStarted = true
                    } else if (DownloadNotificationHelper.canPostNotifications(this@BackgroundDownloadService)) {
                        runCatching {
                            NotificationManagerCompat.from(this@BackgroundDownloadService)
                                .notify(DownloadNotificationHelper.NOTIFICATION_ID_FOREGROUND, notification)
                        }
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = DownloadManagerEngine.getInstance(applicationContext)
        when (intent?.action) {
            ACTION_PAUSE_ALL -> engine.pauseAllActive()
            ACTION_RESUME_ALL -> engine.resumeAllPaused()
            ACTION_CANCEL_ALL -> engine.cancelAllActive()
            else -> {
                if (!isForegroundStarted) {
                    val snap = engine.foregroundState.value
                    val notif = DownloadNotificationHelper.buildDownloadProgressNotification(
                        context = this,
                        title = snap.currentTitle.ifBlank { "Preparing download..." },
                        subtitle = snap.subtitle.ifBlank { "Starting transfer" },
                        downloadedBytes = snap.downloadedBytes,
                        totalBytes = snap.totalBytes,
                        isPaused = snap.allPaused,
                        activeCount = snap.activeCount.coerceAtLeast(1)
                    )
                    startForegroundCompat(notif)
                    isForegroundStarted = true
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                DownloadNotificationHelper.NOTIFICATION_ID_FOREGROUND,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(DownloadNotificationHelper.NOTIFICATION_ID_FOREGROUND, notification)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_DOWNLOADS"
        const val ACTION_PAUSE_ALL = "com.example.action.PAUSE_ALL_DOWNLOADS"
        const val ACTION_RESUME_ALL = "com.example.action.RESUME_ALL_DOWNLOADS"
        const val ACTION_CANCEL_ALL = "com.example.action.CANCEL_ALL_DOWNLOADS"

        fun ensureRunning(context: Context) {
            val intent = Intent(context, BackgroundDownloadService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
