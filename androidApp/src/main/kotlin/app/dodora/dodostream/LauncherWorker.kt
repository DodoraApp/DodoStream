package app.dodora.dodostream

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.dodora.dodostream.shared.launcher.LauncherRows
import co.touchlab.kermit.Logger
import org.koin.core.context.GlobalContext
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

private val log = Logger.withTag("Launcher")

/** Brings the rows on the home screen of the TV up to date when the app closes, and once a day while some of them show catalogs. */
class LauncherWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        try {
            val hasCatalogs = GlobalContext.get().get<LauncherRows>().write(inputData.getBoolean(RENEW, false))
            // Last, because the daily work may cancel itself here.
            keepDaily(applicationContext, hasCatalogs)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // The next run repairs it.
            log.w { "The home screen was not written: ${error::class.simpleName}" }
        }
        return Result.success()
    }

    companion object {
        const val ONCE = "launcher-rows"
        const val DAILY = "launcher-rows-daily"
        private const val RENEW = "renew"
        private const val HOURS_BETWEEN = 24L

        /** Writes the rows from what is on the device, where there is a home screen that takes them. */
        fun write(context: Context) {
            if (!GlobalContext.get().get<LauncherRows>().isSupported) return
            val request = OneTimeWorkRequestBuilder<LauncherWorker>().setInputData(workDataOf(RENEW to false)).build()
            val _ = WorkManager.getInstance(context).enqueueUniqueWork(ONCE, ExistingWorkPolicy.REPLACE, request)
        }

        /** Catalogs are asked for at most once a day while the app is closed, and not at all without one on the home screen. */
        internal fun keepDaily(
            context: Context,
            hasCatalogs: Boolean,
        ) {
            val work = WorkManager.getInstance(context)
            if (!hasCatalogs) {
                val _ = work.cancelUniqueWork(DAILY)
                return
            }
            val request =
                PeriodicWorkRequestBuilder<LauncherWorker>(HOURS_BETWEEN, TimeUnit.HOURS)
                    .setInputData(workDataOf(RENEW to true))
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            val _ = work.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
