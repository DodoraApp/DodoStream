package app.dodora.dodostream

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.downloads_title
import app.dodora.dodostream.shared.feature.downloads.DownloadNotice
import org.jetbrains.compose.resources.getString

/** The one line about downloads in the notifications of the system. Without the permission it stays silent. */
class DownloadNotification(
    private val context: Context,
) {
    private val manager = NotificationManagerCompat.from(context)

    suspend fun foreground(notice: DownloadNotice): ForegroundInfo {
        val notification = build(notice)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(RUNNING, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(RUNNING, notification)
        }
    }

    suspend fun show(notice: DownloadNotice) = post(RUNNING, build(notice))

    suspend fun showEnd(notice: DownloadNotice) = post(ENDED, build(notice))

    fun clear() = manager.cancel(RUNNING)

    private fun post(
        id: Int,
        notification: Notification,
    ) {
        val isAllowed =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (isAllowed) manager.notify(id, notification)
    }

    private suspend fun build(notice: DownloadNotice): Notification {
        // Also renames it after a change of the language.
        manager.createNotificationChannel(
            NotificationChannelCompat
                .Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(getString(Res.string.downloads_title))
                .build(),
        )
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val progress = notice.progress
        return NotificationCompat
            .Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOnlyAlertOnce(true)
            .setOngoing(progress != null)
            .setAutoCancel(progress == null)
            .apply { if (progress != null) setProgress(FULL, (progress * FULL).toInt(), progress == 0f) }
            .build()
    }

    companion object {
        const val CHANNEL = "downloads"
        const val RUNNING = 1
        const val ENDED = 2
        private const val FULL = 100
    }
}
