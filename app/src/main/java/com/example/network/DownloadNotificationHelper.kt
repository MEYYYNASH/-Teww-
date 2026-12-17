package com.example.network

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Manages Android notification channels and live progress notifications for both
 * audio track downloads (with Pause / Resume / Cancel actions) and GitHub Release APK updates.
 */
object DownloadNotificationHelper {
    const val CHANNEL_DOWNLOADS = "teww_downloads"
    const val CHANNEL_UPDATES = "teww_updates"
    const val NOTIFICATION_ID_FOREGROUND = 4101
    const val NOTIFICATION_ID_COMPLETE = 4102
    const val NOTIFICATION_ID_APK_UPDATE = 4201

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val dlChannel = NotificationChannel(
            CHANNEL_DOWNLOADS,
            "Music Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live progress bar for offline song downloads"
            setShowBadge(false)
        }
        val updChannel = NotificationChannel(
            CHANNEL_UPDATES,
            "App Releases & Updates",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live progress bar for TEWW Music APK updates"
            setShowBadge(false)
        }
        nm.createNotificationChannel(dlChannel)
        nm.createNotificationChannel(updChannel)
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildDownloadProgressNotification(
        context: Context,
        title: String,
        subtitle: String,
        downloadedBytes: Long,
        totalBytes: Long,
        isPaused: Boolean,
        activeCount: Int
    ): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseOrResumeAction = if (isPaused) {
            BackgroundDownloadService.ACTION_RESUME_ALL
        } else {
            BackgroundDownloadService.ACTION_PAUSE_ALL
        }
        val pauseResumeIntent = Intent(context, BackgroundDownloadService::class.java).apply {
            action = pauseOrResumeAction
        }
        val pauseResumePending = PendingIntent.getService(
            context,
            101,
            pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(context, BackgroundDownloadService::class.java).apply {
            action = BackgroundDownloadService.ACTION_CANCEL_ALL
        }
        val cancelPending = PendingIntent.getService(
            context,
            102,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pct = if (totalBytes > 0L) {
            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val indeterminate = !isPaused && totalBytes <= 0L
        val heading = if (activeCount > 1) {
            "$title (+${activeCount - 1} more)"
        } else {
            title
        }

        return NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notif_teww_wave)
            .setContentTitle(heading)
            .setContentText(subtitle)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(100, pct, indeterminate)
            .setContentIntent(openPending)
            .addAction(
                0,
                if (isPaused) "Resume" else "Pause",
                pauseResumePending
            )
            .addAction(0, "Cancel", cancelPending)
            .build()
    }

    fun notifyDownloadComplete(
        context: Context,
        title: String,
        exportedToMusicFolder: Boolean
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            103,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (exportedToMusicFolder) {
            "Saved to Library & Music/TEWW Music"
        } else {
            "Saved to offline Library"
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notif_teww_wave)
            .setContentTitle("Downloaded: $title")
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openPending)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_COMPLETE, notif)
        }
    }

    fun notifyApkProgress(
        context: Context,
        versionTag: String,
        downloadedBytes: Long,
        totalBytes: Long,
        done: Boolean = false,
        error: String? = null
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val pct = if (totalBytes > 0L) {
            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else 0

        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_notif_teww_wave)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        when {
            error != null -> {
                builder.setContentTitle("TEWW Music $versionTag update failed")
                    .setContentText(error)
                    .setAutoCancel(true)
                    .setOngoing(false)
            }
            done -> {
                builder.setContentTitle("TEWW Music $versionTag ready to install")
                    .setContentText("Tap Releases in TEWW Music to finish installing")
                    .setAutoCancel(true)
                    .setOngoing(false)
            }
            else -> {
                val mbText = if (totalBytes > 0L) {
                    "${formatMb(downloadedBytes)} / ${formatMb(totalBytes)} ($pct%)"
                } else {
                    formatMb(downloadedBytes)
                }
                builder.setContentTitle("Downloading TEWW Music $versionTag")
                    .setContentText(mbText)
                    .setOngoing(true)
                    .setProgress(100, pct, totalBytes <= 0L)
            }
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_APK_UPDATE, builder.build())
        }
    }

    fun cancelApkNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_APK_UPDATE)
        }
    }

    fun formatMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format("%.1f MB", mb)
    }
}
