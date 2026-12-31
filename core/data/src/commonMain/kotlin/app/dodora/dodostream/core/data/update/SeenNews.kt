package app.dodora.dodostream.core.data.update

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Up to which version somebody at this device knows what is new. */
class SeenNews(
    private val store: UserStore,
    environment: PlatformEnvironment,
) {
    /** The version that runs now. */
    val current: AppVersion = AppVersion.parse(environment.appVersion) ?: Nothing

    /** Nobody has seen anything after an update from a version that did not keep this. */
    val upTo: Flow<AppVersion> =
        store
            .observe { settingQueriesQueries.deviceSetting(NAME) }
            .map { stored -> stored.firstOrNull()?.let(AppVersion::parse) ?: Nothing }
            .distinctUntilChanged()

    /** Somebody saw the news, or has just installed the app, to whom everything is new. */
    suspend fun markSeen() =
        withContext(NonCancellable) {
            store.write {
                val _ = settingQueriesQueries.setDeviceSetting(NAME, current.toString())
            }
        }

    private companion object {
        const val NAME = "news_seen"
        val Nothing = AppVersion(0, 0, 0)
    }
}
