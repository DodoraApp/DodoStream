package app.dodora.dodostream.core.data.update

import app.dodora.dodostream.core.data.db.UserStore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.days

/** What the user can download or install now. */
val UpdateState.waiting: AppUpdate?
    get() =
        when (this) {
            is UpdateState.Available -> update
            is UpdateState.Ready -> update
            is UpdateState.None, is UpdateState.Downloading -> null
        }

/** Whether the app speaks of an update by itself. It does so once a day at most, and at once for a newer one. */
class UpdateReminder(
    updates: AppUpdates,
    private val store: UserStore,
    private val nowMillis: () -> Long,
) {
    /** The update to speak of now. The time counts when the collection begins, which is when somebody opens the app. */
    val due: Flow<AppUpdate?> =
        combine(updates.state, store.observe { settingQueriesQueries.deviceSetting(NAME) }) { state, answered ->
            state.waiting?.takeUnless { it.wasAnswered(answered.firstOrNull()) }
        }.distinctUntilChanged()

    /** The user answered, whatever it was, or saw it elsewhere. */
    suspend fun answered(update: AppUpdate) =
        withContext(NonCancellable) {
            store.write {
                val _ = settingQueriesQueries.setDeviceSetting(NAME, "${update.version}$SEPARATOR${nowMillis()}")
            }
        }

    private fun AppUpdate.wasAnswered(stored: String?): Boolean {
        val at = stored?.substringAfter(SEPARATOR, "")?.toLongOrNull() ?: return false
        // An answer from the future was given on a wrong clock.
        return stored.substringBefore(SEPARATOR) == version.toString() && nowMillis() - at in 0 until REMIND_AFTER.inWholeMilliseconds
    }

    private companion object {
        const val NAME = "update_answered"
        const val SEPARATOR = '|'
        val REMIND_AFTER = 1.days
    }
}
