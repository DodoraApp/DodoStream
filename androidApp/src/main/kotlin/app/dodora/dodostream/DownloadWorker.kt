package app.dodora.dodostream

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.shared.feature.downloads.DownloadNotices
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import kotlin.time.Duration.Companion.seconds

/**
 * Works off the downloads. Android starts it once there is a network it may use, and again after it had to stop it or was
 * switched off itself.
 */
class DownloadWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val downloads = GlobalContext.get().get<Downloads>()
        val notification = DownloadNotification(applicationContext)
        val notices = DownloadNotices()
        try {
            coroutineScope {
                val telling = launch { tell(downloads, notices, notification) }
                downloads.run()
                telling.cancel()
            }
        } finally {
            notification.clear()
        }
        val ended = notices.ended(downloads.all().first())
        if (ended != null && !isInFront()) notification.showEnd(ended)
        return Result.success()
    }

    private suspend fun tell(
        downloads: Downloads,
        notices: DownloadNotices,
        notification: DownloadNotification,
    ) {
        var isForeground = false
        downloads.all().conflate().collect { all ->
            val notice = notices.underWay(all) ?: return@collect
            if (isForeground) {
                notification.show(notice)
            } else {
                isForeground = true
                try {
                    setForeground(notification.foreground(notice))
                } catch (_: IllegalStateException) {
                    // Android may refuse it while the app is closed. Then this run is shorter and the next one goes on.
                    notification.show(notice)
                }
            }
            delay(BETWEEN_NOTICES)
        }
    }

    private fun isInFront() =
        (applicationContext as? DodoApplication)
            ?.platformUi
            ?.activity
            ?.lifecycle
            ?.currentState
            ?.isAtLeast(Lifecycle.State.STARTED) == true

    private companion object {
        val BETWEEN_NOTICES = 1.seconds
    }
}
