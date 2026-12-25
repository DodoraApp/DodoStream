package app.dodora.dodostream.shared.feature.remote

import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_loading
import app.dodora.dodostream.core.designsystem.resources.connections_disconnect
import app.dodora.dodostream.core.designsystem.resources.remote_connected_to
import app.dodora.dodostream.core.designsystem.resources.setup_continue
import app.dodora.dodostream.core.designsystem.resources.setup_name_field
import app.dodora.dodostream.core.designsystem.resources.setup_name_title
import app.dodora.dodostream.core.model.profile.Avatar
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CircleUserRound
import com.composables.icons.lucide.LoaderCircle
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Tv
import com.composables.icons.lucide.Unlink
import org.jetbrains.compose.resources.getString

/** The first question of the setup on the phone. The answer creates the profile, which ends the setup on the TV. */
internal class RemoteName(
    private val deviceName: String,
    private val profiles: ProfileStore,
) {
    private var avatar = Avatar.unlike(emptyList())

    fun isAsked(): Boolean = profiles.profiles.value?.all?.isEmpty() == true

    suspend fun screen() =
        RemoteScreen(
            device = remoteDevice(deviceName),
            title = getString(Res.string.setup_name_title),
            field =
                RemoteField(
                    placeholder = getString(Res.string.setup_name_field),
                    icon = Lucide.CircleUserRound.svgPath(),
                    button = RemoteButton(getString(Res.string.setup_continue), Lucide.ArrowRight.svgPath(), NAME),
                    busy = remoteBusy(),
                    isName = true,
                ),
            tabs = emptyList(),
            rows = emptyList(),
            help = null,
            profiles =
                RemoteProfileView(
                    kind = EDIT,
                    edit =
                        RemoteProfileEdit(
                            avatar = avatar.face(),
                            groups = avatarGroups(avatar),
                            actions = emptyList(),
                        ),
                ),
            checkIcon = Lucide.Check.svgPath(),
        )

    /** Null for anything but a form of the first profile that is still asked for. */
    suspend fun act(
        action: List<String>,
        value: String,
    ): RemoteReply? {
        if (!isAsked()) return null
        return when (action.firstOrNull()) {
            NAME -> {
                if (value.isBlank()) {
                    null
                } else {
                    val _ = profiles.create(value, avatar)
                    RemoteReply()
                }
            }

            REMOTE_PROFILE_COLOR -> {
                avatar.withColor(action.getOrNull(1))?.let { avatar = it } ?: return null
                RemoteReply()
            }

            REMOTE_PROFILE_SYMBOL -> {
                avatar.withSymbol(action.getOrNull(1))?.let { avatar = it } ?: return null
                RemoteReply()
            }

            else -> {
                null
            }
        }
    }

    private companion object {
        const val NAME = "name"
        const val EDIT = "edit"
    }
}

internal suspend fun remoteDevice(name: String) =
    RemoteDevice(
        name = name,
        icon = Lucide.Tv.svgPath(),
        connection = getString(Res.string.remote_connected_to, name),
        leave = RemoteButton(getString(Res.string.connections_disconnect), Lucide.Unlink.svgPath()),
    )

internal suspend fun remoteBusy() = RemoteMark(getString(Res.string.common_loading), Lucide.LoaderCircle.svgPath())
