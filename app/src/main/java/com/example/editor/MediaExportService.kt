package com.example.editor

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
import com.example.R

/**
 * Dedicated foreground export service.
 * CRITICAL: Started ONLY when the user taps Save / Export inside a Video or Audio editing tool,
 * and stopped immediately when the export completes, fails, or is cancelled.
 * NEVER started on app open, onResume, or ViewModel init.
 */
class MediaExportService : Service() {

    companion object {
        const val CHANNEL_ID = "veloplay_media_export"
        const val NOTIFICATION_ID = 4401

        const val ACTION_START = "com.example.editor.ACTION_EXPORT_START"
        const val ACTION_PROGRESS = "com.example.editor.ACTION_EXPORT_PROGRESS"
        const val ACTION_FINISH = "com.example.editor.ACTION_EXPORT_FINISH"
        const val ACTION_CANCEL = "com.example.editor.ACTION_EXPORT_CANCEL"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_PROGRESS = "extra_progress"
        const val EXTRA_INDETERMINATE = "extra_indeterminate"

        @Volatile
        var onCancelRequested: (() -> Unit)? = null

        fun startExport(context: Context, title: String) {
            runCatching {
                val intent = Intent(context, MediaExportService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_TITLE, title)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun updateProgress(context: Context, title: String, progress: Float, indeterminate: Boolean = false) {
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                nm.notify(NOTIFICATION_ID, buildNotification(context, title, (progress * 100).toInt().coerceIn(0, 100), indeterminate))
            }
        }

        fun finishExport(context: Context) {
            runCatching {
                val intent = Intent(context, MediaExportService::class.java).apply {
                    action = ACTION_FINISH
                }
                context.stopService(intent)
            }
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Media Export",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = "Shows progress while exporting edited videos or audio."
                        setShowBadge(false)
                    }
                    nm.createNotificationChannel(ch)
                }
            }
        }

        private fun buildNotification(
            context: Context,
            title: String,
            progressPct: Int,
            indeterminate: Boolean,
        ): Notification {
            ensureChannel(context)
            val cancelIntent = Intent(context, MediaExportService::class.java).apply {
                action = ACTION_CANCEL
            }
            val cancelPi = PendingIntent.getService(
                context,
                910,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_veloplay_notification)
                .setContentTitle(title)
                .setContentText(if (indeterminate) "Processing…" else "Exporting $progressPct%")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progressPct, indeterminate)
                .addAction(0, "Cancel", cancelPi)
                .build()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Exporting media"
                val notification = buildNotification(this, title, 0, true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
            ACTION_PROGRESS -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Exporting media"
                val pct = ((intent.getFloatExtra(EXTRA_PROGRESS, 0f)) * 100).toInt().coerceIn(0, 100)
                val ind = intent.getBooleanExtra(EXTRA_INDETERMINATE, false)
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, buildNotification(this, title, pct, ind))
            }
            ACTION_CANCEL -> {
                onCancelRequested?.invoke()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_FINISH -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }
}
