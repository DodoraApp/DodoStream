package app.dodora.dodostream

import android.content.Context
import android.content.pm.PackageManager
import android.os.StatFs
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import app.dodora.dodostream.core.data.download.DownloadHost
import okio.Path
import okio.Path.Companion.toOkioPath

/** Downloads in the storage of the app, fetched by [DownloadWorker] also while nobody looks at the app. */
class AndroidDownloadHost(
    private val context: Context,
) : DownloadHost {
    override val isSupported =
        context.packageManager.run {
            hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) && !hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        }

    override val directory: Path by lazy { context.filesDir.toOkioPath() / "downloads" }

    /** Without the caches Android could clear, because it clears them only for somebody who reserves the space first. */
    override fun freeBytes(): Long = StatFs(context.filesDir.path).availableBytes

    override fun start(
        anyNetwork: Boolean,
        anew: Boolean,
    ) {
        val network = if (anyNetwork) NetworkType.CONNECTED else NetworkType.UNMETERED
        val request =
            OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .build()
        // Behind one that runs, because that one may be about to end without having seen what is new.
        val policy = if (anew) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.APPEND_OR_REPLACE
        val _ = WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, request)
    }

    companion object {
        const val WORK = "downloads"
    }
}
