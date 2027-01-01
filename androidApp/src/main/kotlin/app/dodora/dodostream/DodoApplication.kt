package app.dodora.dodostream

import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.log.BugLog
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.designsystem.component.AnimatedPictures
import app.dodora.dodostream.shared.artwork.createImageLoader
import app.dodora.dodostream.shared.di.appModule
import co.touchlab.kermit.Logger
import co.touchlab.kermit.platformLogWriter
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toPath
import org.koin.core.context.startKoin
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DodoApplication :
    Application(),
    SingletonImageLoader.Factory {
    val platformUi = AndroidPlatformUi()
    lateinit var startSettings: StartSettingsRepository
        private set
    private val animatedPictures = AnimatedPictures()
    val posterAnimation by lazy { PosterAnimation(this, animatedPictures) }
    private val httpClient by lazy { createDodoHttpClient(OkHttp) }

    override fun onCreate() {
        super.onCreate()
        val environment =
            PlatformEnvironment(
                appVersion = BuildConfig.VERSION_NAME,
                commit = BuildConfig.COMMIT,
                channel = BuildConfig.CHANNEL,
                releasesUrl = BuildConfig.RELEASES_URL.takeIf { it.isNotEmpty() },
                traktClientId = BuildConfig.TRAKT_CLIENT_ID.takeIf { it.isNotEmpty() },
                simklClientId = BuildConfig.SIMKL_CLIENT_ID.takeIf { it.isNotEmpty() },
                deviceName = Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL,
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
                isTelevision = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK),
            )
        val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        // First, so it is read by the time the activity wants to draw.
        startSettings = StartSettingsRepository((filesDir.absolutePath + "/start.json").toPath(), dataStoreScope)
        val bugLog = BugLog((filesDir.absolutePath + "/bug.log").toPath(), System::currentTimeMillis)
        Logger.setLogWriters(platformLogWriter(), bugLog.writer())
        bugLog.note(
            "DodoStream ${BuildConfig.VERSION_NAME} (${BuildConfig.COMMIT}) on " +
                "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, " +
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()),
        )
        // A crash would be the end of the story without its trace in the log.
        val earlier = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            bugLog.note("crash on ${thread.name}\n" + error.stackTraceToString())
            earlier?.uncaughtException(thread, error)
        }
        posterAnimation.refresh()
        val databaseDrivers = AndroidDatabaseDrivers(this)
        startKoin {
            modules(
                appModule(
                    environment = environment,
                    bugLog = bugLog,
                    platformUi = platformUi,
                    connectivity = AndroidConnectivity(this@DodoApplication),
                    httpClient = httpClient,
                    startSettings = startSettings,
                    databaseDrivers = databaseDrivers,
                    userStore = UserStore(databaseDrivers),
                    legacyStorage = AndroidLegacyStorage(this@DodoApplication),
                    playerEngineFactory = Media3PlayerEngineFactory(this@DodoApplication, VideoDisplay { platformUi.activity }),
                    installer = AndroidAppInstaller(this@DodoApplication),
                    downloadHost = AndroidDownloadHost(this@DodoApplication),
                    launcherHost = AndroidLauncherHost(this@DodoApplication, platformUi),
                    secrets = KeystoreBox(),
                    accounts = (filesDir.absolutePath + "/accounts").toPath(),
                    nowMillis = { maxOf(System.currentTimeMillis(), BuildConfig.CHANGED_AT) },
                    shownMillis = System::currentTimeMillis,
                    libraries = { resources.openRawResource(R.raw.aboutlibraries).use { it.readBytes().decodeToString() } },
                    animatedPictures = animatedPictures,
                ),
            )
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        posterAnimation.onLowMemory()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        posterAnimation.onTrimMemory(level)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        createImageLoader(context, httpClient, (cacheDir.absolutePath + "/artwork").toPath())
}
