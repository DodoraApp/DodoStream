package app.dodora.dodostream.shared.feature.player

import androidx.lifecycle.ViewModel
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.shared.title.PlayTarget
import kotlinx.serialization.Serializable

/** A stream picked by hand, for a route. It finds the stream again and holds no address. */
@Serializable
internal data class ChosenStream(
    val addon: Long,
    val value: String,
) {
    constructor(key: StreamKey) : this(key.addon.value, key.value)

    val key: StreamKey get() = StreamKey(AddonId(addon), value)
}

/** Keeps the session while the screen comes and goes, and ends it with the page. */
internal class PlayerViewModel(
    profile: ProfileId,
    target: PlayTarget,
    chosen: ChosenStream?,
    private val playback: Playback,
) : ViewModel() {
    val session = playback.open(profile, target, chosen?.key)

    /** At once, so the sound does not go on while the page fades out. */
    fun close() = playback.close(session)

    override fun onCleared() = playback.close(session)
}
