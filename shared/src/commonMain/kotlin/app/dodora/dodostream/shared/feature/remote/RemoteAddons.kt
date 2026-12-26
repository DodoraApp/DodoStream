package app.dodora.dodostream.shared.feature.remote

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.addons.RemovedAddon
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_active
import app.dodora.dodostream.core.designsystem.resources.addons_help
import app.dodora.dodostream.core.designsystem.resources.addons_help_need
import app.dodora.dodostream.core.designsystem.resources.addons_help_note
import app.dodora.dodostream.core.designsystem.resources.addons_install
import app.dodora.dodostream.core.designsystem.resources.addons_move
import app.dodora.dodostream.core.designsystem.resources.addons_removed
import app.dodora.dodostream.core.designsystem.resources.addons_title
import app.dodora.dodostream.core.designsystem.resources.addons_users
import app.dodora.dodostream.core.designsystem.resources.addons_website
import app.dodora.dodostream.core.designsystem.resources.common_undo
import app.dodora.dodostream.core.designsystem.resources.setup_addon_field
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.offers
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.core.model.setupPage
import app.dodora.dodostream.shared.feature.addons.AddonAction
import app.dodora.dodostream.shared.feature.addons.AddonHelpStep
import app.dodora.dodostream.shared.feature.addons.AddonSearch
import app.dodora.dodostream.shared.feature.addons.actions
import app.dodora.dodostream.shared.feature.addons.icon
import app.dodora.dodostream.shared.feature.addons.label
import app.dodora.dodostream.shared.feature.addons.searchAddon
import app.dodora.dodostream.shared.feature.addons.status
import app.dodora.dodostream.shared.feature.addons.title
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.GripVertical
import com.composables.icons.lucide.Link
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Puzzle
import com.composables.icons.lucide.Undo2
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import org.jetbrains.compose.resources.getString

/**
 * The add-ons on the phone. The connection is not encrypted, so nothing here holds the address of an installed add-on:
 * the phone knows it by its ID.
 */
internal class RemoteAddons(
    private val deviceName: String,
    private val store: AddonStore,
    private val profiles: Flow<Profiles?>,
) {
    /** The last one that a phone removed, until it is brought back. */
    private val removed = MutableStateFlow<RemovedAddon?>(null)

    suspend fun screen(): RemoteScreen {
        val addons = store.installed.first()
        val people = profiles.first()?.all.orEmpty()
        return RemoteScreen(
            device = remoteDevice(deviceName),
            title = getString(Res.string.addons_title),
            tabs = emptyList(),
            field =
                RemoteField(
                    placeholder = getString(Res.string.setup_addon_field),
                    icon = Lucide.Link.svgPath(),
                    button = RemoteButton(getString(Res.string.addons_install), Lucide.Plus.svgPath(), INSTALL),
                    busy = remoteBusy(),
                ),
            rows = addons.map { it.row(people) },
            move = if (addons.size > 1) RemoteButton(getString(Res.string.addons_move), Lucide.GripVertical.svgPath(), ORDER) else null,
            help = help(),
            checkIcon = Lucide.Check.svgPath(),
        )
    }

    private suspend fun help() =
        RemoteHelp(
            title = getString(Res.string.addons_help),
            need = getString(Res.string.addons_help_need),
            steps =
                AddonHelpStep.entries.map { step ->
                    RemoteHelpStep(getString(step.title), getString(step.text), step.icon.svgPath())
                },
            note = getString(Res.string.addons_help_note),
        )

    /** Does what a press on the phone asks for, or gives null when there is no such thing any more. */
    suspend fun act(
        action: List<String>,
        value: String,
    ): RemoteReply? {
        val name = action.firstOrNull()
        return when (name) {
            INSTALL -> {
                install(value)
            }

            ORDER -> {
                val order = value.split(',').map { AddonId(it.toLongOrNull() ?: return null) }
                store.reorder(order)
                RemoteReply()
            }

            RESTORE -> {
                removed.getAndUpdate { null }?.let { store.restore(it) }
                RemoteReply()
            }

            else -> {
                val id = action.getOrNull(1)?.toLongOrNull()
                val addon = store.installed.first().firstOrNull { it.id.value == id } ?: return null
                when (name) {
                    REMOVE -> remove(addon)
                    RETRY -> retry(addon)
                    USE, LEAVE -> use(addon, action.getOrNull(2)?.toLongOrNull(), name == USE)
                    else -> null
                }
            }
        }
    }

    private suspend fun people() = profiles.first()?.all.orEmpty()

    private suspend fun InstalledAddon.row(people: List<Profile>): RemoteRow {
        val isShared = people.size > 1
        val status = status(store.silence(this))
        val isOff = users.isEmpty()
        return RemoteRow(
            id = id.value.toString(),
            title = manifest.name,
            icon = Lucide.Puzzle.svgPath(),
            logo = manifest.logo?.takeIf { it.isPublicBeside(url) },
            marks = manifest.offers().map { RemoteMark(getString(it.label), it.icon.svgPath()) },
            about = if (status.isProblem || isOff) status.read() else null,
            isProblem = status.isProblem,
            isOff = isOff,
            question = if (isShared) getString(Res.string.addons_users) else null,
            choices =
                people.map { profile ->
                    val isOn = profile.id in users
                    RemoteChoice(
                        text = if (isShared) profile.name else getString(Res.string.addons_active),
                        isOn = isOn,
                        action = "${if (isOn) LEAVE else USE}/${id.value}/${profile.id.value}",
                        face = if (isShared) profile.avatar.face() else null,
                    )
                },
            // The page moves a row by its handle.
            buttons = actions(canMove = false).mapNotNull { button(it, getString(it.title)) },
        )
    }

    private fun InstalledAddon.button(
        action: AddonAction,
        text: String,
    ): RemoteButton? {
        val icon = action.icon.svgPath()
        return when (action) {
            AddonAction.Retry -> RemoteButton(text, icon, "$RETRY/${id.value}")
            AddonAction.Move -> null
            AddonAction.Configure -> publicSetupPage(url)?.let { RemoteButton(text, icon, link = it) }
            AddonAction.Remove -> RemoteButton(text, icon, "$REMOVE/${id.value}")
        }
    }

    private suspend fun install(address: String): RemoteReply =
        when (val answer = searchAddon(address, store::find)) {
            is AddonSearch.Found -> {
                RemoteReply(opened = store.install(answer.addon).value.toString())
            }

            is AddonSearch.Problem -> {
                RemoteReply(
                    problem = getString(answer.text),
                    // Whoever typed the address already knows what is in it.
                    button =
                        answer.setupPage?.let {
                            RemoteButton(
                                getString(Res.string.addons_website),
                                Lucide.ExternalLink.svgPath(),
                                link = it,
                            )
                        },
                )
            }
        }

    private suspend fun remove(addon: InstalledAddon): RemoteReply? {
        removed.value = store.remove(addon.id) ?: return null
        return RemoteReply(
            notice = getString(Res.string.addons_removed, addon.manifest.name),
            button = RemoteButton(getString(Res.string.common_undo), Lucide.Undo2.svgPath(), RESTORE),
        )
    }

    private suspend fun retry(addon: InstalledAddon): RemoteReply {
        try {
            store.retry(addon)
        } catch (_: RequestError) {
            // The row still says for how long it has been silent.
        }
        return RemoteReply()
    }

    private suspend fun use(
        addon: InstalledAddon,
        person: Long?,
        isUsed: Boolean,
    ): RemoteReply? {
        val profile = people().firstOrNull { it.id.value == person } ?: return null
        store.setUsed(profile.id, addon.id, isUsed)
        return RemoteReply()
    }

    private companion object {
        const val INSTALL = "install"
        const val ORDER = "order"
        const val RESTORE = "restore"
        const val REMOVE = "remove"
        const val RETRY = "retry"
        const val USE = "use"
        const val LEAVE = "leave"
    }
}

/** The page where the add-on is set up, or null when its address has more than a host, because that may be a key. */
private fun publicSetupPage(url: String): String? =
    setupPage(url).takeIf { page -> '@' !in page && page.substringAfter("://").count { it == '/' } == 1 }
