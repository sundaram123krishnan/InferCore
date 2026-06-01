package com.example.infercore.services.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.displayFileName
import com.example.infercore.domain.util.progressPercent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadNotifications @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
) {

    private val items = ConcurrentHashMap<String, DownloadState.Downloading>()

    private val notificationManager: NotificationManager?
        get() = appContext.getSystemService(NotificationManager::class.java)

    init {
        ensureChannel()
        cancelStaleNotifications()
    }

    fun showItem(id: String, update: DownloadState.Downloading) {
        items[id] = update
        notificationManager?.notify(notificationId(id), buildItem(id, update))
        refreshSummary()
    }

    fun removeItem(id: String) {
        val wasPresent = items.remove(id) != null
        notificationManager?.cancel(notificationId(id))
        if (!wasPresent) return
        if (items.isEmpty()) notificationManager?.cancel(SUMMARY_ID) else refreshSummary()
    }

    fun clearAll() {
        val ids = items.keys.toList()
        items.clear()
        val nm = notificationManager ?: return
        ids.forEach { nm.cancel(notificationId(it)) }
        nm.cancel(SUMMARY_ID)
    }

    fun summaryNotification(): Notification = buildSummary(items.size, aggregatePercent())

    private fun ensureChannel() {
        val nm = notificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW),
        )
    }


    private fun cancelStaleNotifications() {
        val nm = notificationManager ?: return
        nm.activeNotifications
            .filter { it.notification.channelId == CHANNEL_ID }
            .forEach { nm.cancel(it.id) }
    }

    private fun refreshSummary() {
        notificationManager?.notify(SUMMARY_ID, buildSummary(items.size, aggregatePercent()))
    }

    private fun aggregatePercent(): Int? {
        if (items.isEmpty()) return null
        val total = items.values.sumOf { it.totalBytes }
        if (total <= 0) return null
        return progressPercent(items.values.sumOf { it.bytesDone }, total)
    }

    private fun buildItem(id: String, item: DownloadState.Downloading): Notification {
        val indeterminate = item.totalBytes <= 0
        val percent = progressPercent(item.bytesDone, item.totalBytes)
        val speed = if (item.mbps > 0.01) " · %.1f MB/s".format(item.mbps) else ""
        val text = if (indeterminate) "Starting…" else "$percent%$speed"
        return NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setContentTitle(item.source.displayFileName)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setGroup(GROUP_KEY)
            .setProgress(100, percent, indeterminate)
            .addAction(0, "Stop", cancelOneIntent(id))
            .build()
    }

    private fun buildSummary(count: Int, aggregatePercent: Int?): Notification {
        val title = when (count) {
            0 -> "Starting download"
            1 -> "Downloading 1 model"
            else -> "Downloading $count models"
        }
        val text = aggregatePercent?.let { "$it%" } ?: "Preparing…"
        val percent = aggregatePercent ?: 0
        return NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setProgress(100, percent, aggregatePercent == null)
            .addAction(0, "Stop all", cancelAllIntent())
            .build()
    }

    private fun cancelOneIntent(id: String): PendingIntent {
        val intent = Intent(appContext, DownloadService::class.java).apply {
            action = DownloadService.ACTION_CANCEL_ONE
            putExtra(DownloadService.EXTRA_ID, id)
        }
        return PendingIntent.getService(
            appContext, notificationId(id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancelAllIntent(): PendingIntent {
        val intent = Intent(appContext, DownloadService::class.java).apply {
            action = DownloadService.ACTION_CANCEL_ALL
        }
        return PendingIntent.getService(
            appContext, SUMMARY_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notificationId(id: String): Int {
        val mask = 0x7FFFFFFF
        val base = SUMMARY_ID + 1
        return base + ((id.hashCode() and mask) % ID_RANGE)
    }

    companion object {
        const val CHANNEL_ID = "model_downloads"
        const val CHANNEL_NAME = "Model downloads"
        const val GROUP_KEY = "com.example.infercore.MODEL_DOWNLOADS"
        const val SUMMARY_ID = 4242

        private const val ID_RANGE = 1_000_000
    }
}
