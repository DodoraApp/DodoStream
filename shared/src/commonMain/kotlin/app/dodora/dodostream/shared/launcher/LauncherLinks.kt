package app.dodora.dodostream.shared.launcher

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.shared.title.ShownTitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

/** The card somebody pressed on the home screen of the TV. It waits here until its profile is watching. */
class LauncherLinks {
    private val links = MutableStateFlow<LauncherLink?>(null)
    internal val waiting: StateFlow<LauncherLink?> = links.asStateFlow()

    /** Any app can send a [link], so one that makes no sense is ignored. */
    fun open(link: String) {
        links.value =
            try {
                DodoJson.decodeFromString(LauncherLink.serializer(), link)
            } catch (_: SerializationException) {
                return
            }
    }

    internal fun close() {
        links.value = null
    }
}

@Serializable
internal data class LauncherLink(
    val profile: Long,
    val title: ShownTitle,
    /** The title in the library when the card continues it. What to play is looked up then, because it may have moved on. */
    val resumes: Long? = null,
) {
    fun stored(): String = DodoJson.encodeToString(serializer(), this)
}
