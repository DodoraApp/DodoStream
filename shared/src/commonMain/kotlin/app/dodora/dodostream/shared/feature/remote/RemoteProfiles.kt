package app.dodora.dodostream.shared.feature.remote

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_save
import app.dodora.dodostream.core.designsystem.resources.common_cancel
import app.dodora.dodostream.core.designsystem.resources.pin_enter
import app.dodora.dodostream.core.designsystem.resources.pin_pause
import app.dodora.dodostream.core.designsystem.resources.pin_wrong
import app.dodora.dodostream.core.designsystem.resources.profile_pin
import app.dodora.dodostream.core.designsystem.resources.profiles_add
import app.dodora.dodostream.core.designsystem.resources.profiles_create
import app.dodora.dodostream.core.designsystem.resources.profiles_locked
import app.dodora.dodostream.core.designsystem.resources.profiles_new_title
import app.dodora.dodostream.core.designsystem.resources.profiles_title
import app.dodora.dodostream.core.designsystem.resources.remote_edit_profile
import app.dodora.dodostream.core.designsystem.resources.remote_name_required
import app.dodora.dodostream.core.designsystem.resources.remote_pin_four
import app.dodora.dodostream.core.designsystem.resources.setup_continue
import app.dodora.dodostream.core.designsystem.resources.setup_name_field
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.Pin
import app.dodora.dodostream.core.model.profile.PinCheck
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.shared.feature.addons.addonPlaces
import app.dodora.dodostream.shared.feature.profiles.icon
import app.dodora.dodostream.shared.feature.profiles.tone
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CircleUserRound
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.X
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.getString
import kotlin.time.Duration

/**
 * The profiles on the phone: adding one and changing its name and avatar. A profile with a PIN asks for it here first,
 * before its name and avatar can be changed.
 */
internal class RemoteProfiles(
    private val deviceName: String,
    private val store: ProfileStore,
    private val addons: AddonStore,
) {
    private sealed interface Pending {
        /** [profileId] null for a new one; [avatar] is what the choices make of it. */
        data class Edit(
            val profileId: ProfileId?,
            var avatar: Avatar,
        ) : Pending

        data class Pin(
            val profileId: ProfileId,
        ) : Pending
    }

    private var pending: Pending? = null

    /** Leaves whatever was open; a new phone and another tab start on the list. */
    fun reset() {
        pending = null
    }

    suspend fun screen(): RemoteScreen {
        val current = store.profiles.value ?: Profiles(emptyList())
        return when (val open = pending) {
            null -> listScreen(current)
            is Pending.Edit -> editScreen(current, open)
            is Pending.Pin -> pinScreen(current, open)
        }
    }

    /** Does what a press on the phone asks for, or gives null when there is no such thing any more. */
    suspend fun act(
        action: List<String>,
        value: String,
    ): RemoteReply? {
        val current = store.profiles.value ?: return null
        return when (action.firstOrNull()) {
            EDIT -> {
                editProfile(current, action.getOrNull(1)?.toLongOrNull())
            }

            ADD -> {
                pending = Pending.Edit(null, Avatar.unlike(current.all.map { it.avatar }))
                RemoteReply()
            }

            SAVE -> {
                save(current, value)
            }

            CANCEL -> {
                pending = null
                RemoteReply()
            }

            REMOTE_PROFILE_COLOR -> {
                changeAvatar(openEdit(), action.getOrNull(1))
            }

            REMOTE_PROFILE_SYMBOL -> {
                changeAvatar(openEdit(), action.getOrNull(1))
            }

            PIN -> {
                submitPin(current, value)
            }

            else -> {
                null
            }
        }
    }

    private suspend fun listScreen(current: Profiles): RemoteScreen {
        val active = current.active?.id
        val installed = addons.installed.first()
        val people =
            current.all.map { profile ->
                val used = installed.filter { profile.id in it.users }
                RemotePerson(
                    id = profile.id.value.toString(),
                    name = profile.name,
                    face = profile.avatar.face(),
                    isActive = profile.id == active,
                    isLocked = profile.locked,
                    lockLabel = if (profile.locked) getString(Res.string.profiles_locked, profile.name) else null,
                    places = addonPlaces(used).map { it.toRemote() },
                    editAction = "$EDIT/${profile.id.value}",
                )
            }
        return screen(
            title = getString(Res.string.profiles_title),
            profiles =
                RemoteProfileView(
                    kind = LIST,
                    list =
                        RemoteProfileList(
                            people = people,
                            add = RemoteButton(getString(Res.string.profiles_add), Lucide.Plus.svgPath(), ADD),
                            editIcon = Lucide.Pencil.svgPath(),
                            lockIcon = Lucide.Lock.svgPath(),
                        ),
                ),
        )
    }

    private suspend fun editScreen(
        current: Profiles,
        open: Pending.Edit,
    ): RemoteScreen {
        val existing = open.profileId?.let { id -> current.all.firstOrNull { it.id == id } }
        if (open.profileId != null && existing == null) {
            pending = null
            return listScreen(current)
        }
        val isNew = existing == null
        val groups = avatarGroups(open.avatar)
        val field =
            RemoteField(
                placeholder = getString(Res.string.setup_name_field),
                icon = Lucide.CircleUserRound.svgPath(),
                button =
                    RemoteButton(
                        getString(if (isNew) Res.string.profiles_create else Res.string.addons_save),
                        Lucide.ArrowRight.svgPath(),
                        SAVE,
                    ),
                busy = remoteBusy(),
                isName = true,
                id = existing?.let { "profile-edit-${it.id.value}" } ?: "profile-new",
                value = existing?.name,
            )
        return screen(
            title = getString(if (isNew) Res.string.profiles_new_title else Res.string.remote_edit_profile),
            field = field,
            profiles =
                RemoteProfileView(
                    kind = EDIT,
                    edit =
                        RemoteProfileEdit(
                            avatar = open.avatar.face(),
                            groups = groups,
                            actions = listOf(RemoteButton(getString(Res.string.common_cancel), Lucide.X.svgPath(), CANCEL)),
                        ),
                ),
        )
    }

    private suspend fun pinScreen(
        current: Profiles,
        open: Pending.Pin,
    ): RemoteScreen {
        val profile = current.all.firstOrNull { it.id == open.profileId }
        if (profile == null) {
            pending = null
            return listScreen(current)
        }
        val field =
            RemoteField(
                placeholder = getString(Res.string.profile_pin),
                icon = Lucide.Lock.svgPath(),
                button = RemoteButton(getString(Res.string.setup_continue), Lucide.ArrowRight.svgPath(), PIN),
                busy = remoteBusy(),
                isPin = true,
                maxLength = Pin.LENGTH,
                id = "pin-${profile.id.value}",
            )
        return screen(
            title = getString(Res.string.pin_enter, profile.name),
            field = field,
            profiles =
                RemoteProfileView(
                    kind = PIN,
                    pin = RemotePin(actions = listOf(RemoteButton(getString(Res.string.common_cancel), Lucide.X.svgPath(), CANCEL))),
                ),
        )
    }

    private suspend fun screen(
        title: String,
        field: RemoteField? = null,
        profiles: RemoteProfileView? = null,
    ) = RemoteScreen(
        device = remoteDevice(deviceName),
        title = title,
        tabs = emptyList(),
        field = field,
        rows = emptyList(),
        help = null,
        profiles = profiles,
        checkIcon = Lucide.Check.svgPath(),
    )

    private suspend fun editProfile(
        current: Profiles,
        id: Long?,
    ): RemoteReply? {
        val profile = current.all.firstOrNull { it.id.value == id } ?: return null
        pending =
            if (profile.locked) {
                Pending.Pin(profile.id)
            } else {
                Pending.Edit(profile.id, profile.avatar)
            }
        return RemoteReply()
    }

    private suspend fun save(
        current: Profiles,
        value: String,
    ): RemoteReply? {
        val open = pending as? Pending.Edit ?: return null
        val name = value.trim()
        if (name.isEmpty()) return RemoteReply(problem = getString(Res.string.remote_name_required))
        val id = open.profileId
        if (id == null) {
            val _ = store.create(name, open.avatar, makeActive = false)
        } else {
            val profile = current.all.firstOrNull { it.id == id } ?: return null
            store.edit(profile.id, name, open.avatar)
        }
        pending = null
        return RemoteReply()
    }

    private fun openEdit(): Pending.Edit? = pending as? Pending.Edit

    private fun changeAvatar(
        open: Pending.Edit?,
        key: String?,
    ): RemoteReply? {
        if (open == null) return null
        val changed = open.avatar.withColor(key) ?: open.avatar.withSymbol(key) ?: return null
        open.avatar = changed
        return RemoteReply()
    }

    private suspend fun submitPin(
        current: Profiles,
        value: String,
    ): RemoteReply? {
        val open = pending as? Pending.Pin ?: return null
        val profile: Profile =
            current.all.firstOrNull { it.id == open.profileId } ?: run {
                pending = null
                return RemoteReply()
            }
        if (value.length != Pin.LENGTH || value.any { !it.isDigit() }) {
            return RemoteReply(problem = getString(Res.string.remote_pin_four))
        }
        return when (val result = store.checkPin(profile.id, value)) {
            PinCheck.Right -> {
                pending = Pending.Edit(profile.id, profile.avatar)
                RemoteReply()
            }

            is PinCheck.Wrong -> {
                RemoteReply(problem = pinProblem(result))
            }
        }
    }

    private suspend fun pinProblem(wrong: PinCheck.Wrong): String =
        if (wrong.pause > Duration.ZERO) {
            getString(Res.string.pin_pause, wrong.pause.toClock())
        } else {
            getString(Res.string.pin_wrong)
        }

    private companion object {
        const val LIST = "list"
        const val EDIT = "edit"
        const val PIN = "pin"
        const val ADD = "add"
        const val SAVE = "save"
        const val CANCEL = "cancel"
    }
}

private fun Duration.toClock(): String = toComponents { minutes, seconds, _ -> "$minutes:${seconds.toString().padStart(2, '0')}" }
