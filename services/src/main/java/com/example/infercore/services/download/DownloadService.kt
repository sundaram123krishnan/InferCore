package com.example.infercore.services.download

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class DownloadService : Service() {

    @Inject lateinit var controller: DownloadController
    @Inject lateinit var notifications: DownloadNotifications

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val summary = notifications.summaryNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                DownloadNotifications.SUMMARY_ID,
                summary,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(DownloadNotifications.SUMMARY_ID, summary)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_ONE -> intent.getStringExtra(EXTRA_ID)?.let(controller::cancelOne)
            ACTION_CANCEL_ALL -> controller.cancelAll()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        notifications.clearAll()
        super.onDestroy()
    }

    companion object {
        const val ACTION_CANCEL_ONE = "com.example.infercore.action.CANCEL_DOWNLOAD"
        const val ACTION_CANCEL_ALL = "com.example.infercore.action.CANCEL_ALL_DOWNLOADS"
        const val EXTRA_ID = "com.example.infercore.extra.DOWNLOAD_ID"

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, DownloadService::class.java),
                )
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, DownloadService::class.java)) }
        }
    }
}
