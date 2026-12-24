package app.dodora.dodostream.shared.feature.addons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.designsystem.component.DodoAddonLogo
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoReorderHandle
import app.dodora.dodostream.core.designsystem.component.DodoReorderItem
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoTopBar
import app.dodora.dodostream.core.designsystem.component.DodoUser
import app.dodora.dodostream.core.designsystem.component.DodoUserStack
import app.dodora.dodostream.core.designsystem.component.dodoReorderable
import app.dodora.dodostream.core.designsystem.component.rememberDodoReorderState
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_install
import app.dodora.dodostream.core.designsystem.resources.addons_off
import app.dodora.dodostream.core.designsystem.resources.addons_title
import app.dodora.dodostream.core.designsystem.resources.addons_users_count
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.shared.feature.profiles.icon
import app.dodora.dodostream.shared.feature.profiles.tone
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The add-ons of the app in their order, and who uses each. A press opens the [AddonPanel], where everything happens. */
@Composable
internal fun AddonsPage(
    profiles: Profiles,
    onRemove: (InstalledAddon) -> Unit,
    onConfigure: (InstalledAddon) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<AddonStore>()
    val scope = rememberCoroutineScope()
    val installed by store.installed.collectAsStateWithLifecycle(null)
    val addons = installed ?: return
    val touch = LocalInputModeManager.current.inputMode == InputMode.Touch
    var panel by rememberSaveable { mutableStateOf<String?>(null) }

    val list = rememberLazyListState()
    val keys = remember(addons) { addons.map { it.key } }
    val reorder =
        rememberDodoReorderState(list, keys, onDrop = { order, _ ->
            scope.launch { store.reorder(order.map { AddonId(it.toLong()) }) }
        })
    val shown = reorder.sorted(addons) { it.key }
    val focus = rememberListFocus("addons", keys + ADD, list)
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = reorder.carried != null,
        onBackCompleted = reorder::cancel,
    )
    ProvideFocusScrollMargin {
        Column(
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = DodoTheme.windowSizeClass.pageGutter)
                .padding(top = DodoDimens.spacing.s)
                .testTag("addons"),
        ) {
            DodoTopBar(title = stringResource(Res.string.addons_title), onBack = onBack)
            LazyColumn(
                state = list,
                modifier = Modifier.weight(1f).dodoReorderable(reorder),
                contentPadding = PaddingValues(vertical = DodoDimens.spacing.m),
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
            ) {
                itemsIndexed(shown, key = { _, addon -> addon.key }) { index, addon ->
                    DodoReorderItem(reorder, addon.key) {
                        AddonRow(
                            addon = addon,
                            store = store,
                            people = profiles.all,
                            onClick = { if (reorder.carried == null) panel = addon.key else reorder.drop() },
                            modifier = focus.item(keys.indexOf(addon.key), initial = index == 0).testTag("addon-${addon.key}"),
                            end = {
                                when {
                                    reorder.carried == addon.key && !touch -> {
                                        DodoIcon(Lucide.ArrowUpDown, contentDescription = null)
                                    }

                                    touch && shown.size > 1 -> {
                                        DodoReorderHandle(
                                            reorder,
                                            addon.key,
                                            Modifier.testTag("addon-handle-${addon.key}"),
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
                item(key = ADD) {
                    DodoListItem(
                        title = stringResource(Res.string.addons_install),
                        onClick = { if (reorder.carried == null) panel = ADD else reorder.drop() },
                        leading = { DodoAvatar(icon = Lucide.Plus, contentDescription = null, size = DodoDimens.addons.logo) },
                        modifier = Modifier.animateItem().then(focus.item(keys.size, initial = addons.isEmpty())).testTag("addon-new"),
                    )
                }
            }
        }
    }
    panel?.let { opened ->
        AddonPanel(
            addon = addons.firstOrNull { it.key == opened },
            profiles = profiles,
            onInstall = { panel = if (profiles.all.size > 1) it.key else null },
            onConfigure = onConfigure,
            onMove = if (!touch && addons.size > 1) ({ id: AddonId -> reorder.carry(id.key) }) else null,
            onRemove = onRemove,
            onClose = { panel = null },
        )
    }
}

@Composable
private fun AddonRow(
    addon: InstalledAddon,
    store: AddonStore,
    people: List<Profile>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit,
) {
    val silence = store.silence(addon)
    DodoListItem(
        title = addon.manifest.name,
        description =
            when {
                addon.users.isEmpty() -> stringResource(Res.string.addons_off)
                silence != null -> silence.silenceText()
                else -> addon.manifest.offerText().ifEmpty { null }
            },
        descriptionIsError = silence != null && addon.users.isNotEmpty(),
        onClick = onClick,
        leading = { DodoAddonLogo(addon.manifest.logo) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
                if (people.size > 1) Users(addon, people)
                end()
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun Users(
    addon: InstalledAddon,
    people: List<Profile>,
) {
    if (people.size > MOST_AVATARS) {
        DodoText(
            text = stringResource(Res.string.addons_users_count, people.count { it.id in addon.users }, people.size),
            style = DodoTheme.typography.label,
            color = DodoTheme.colors.onSurfaceVariant,
        )
    } else {
        DodoUserStack(
            users = people.map { DodoUser(it.avatar.symbol.icon, it.avatar.color.tone, active = it.id in addon.users) },
            contentDescription = people.filter { it.id in addon.users }.joinToString { it.name },
        )
    }
}

private val InstalledAddon.key get() = id.value.toString()
private val AddonId.key get() = value.toString()

private const val ADD = "add"

/** More would leave no room for the name on a phone. */
private const val MOST_AVATARS = 4
