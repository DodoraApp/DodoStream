package app.dodora.dodostream.shared.feature.addons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.designsystem.component.DodoAddonLogo
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoUserToggle
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_active
import app.dodora.dodostream.core.designsystem.resources.addons_configure
import app.dodora.dodostream.core.designsystem.resources.addons_install
import app.dodora.dodostream.core.designsystem.resources.addons_move
import app.dodora.dodostream.core.designsystem.resources.addons_remove
import app.dodora.dodostream.core.designsystem.resources.addons_remove_for_all
import app.dodora.dodostream.core.designsystem.resources.addons_users
import app.dodora.dodostream.core.designsystem.resources.common_loading
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.setup_addon_install
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.isConfigurable
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.shared.feature.profiles.icon
import app.dodora.dodostream.shared.feature.profiles.tone
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Settings2
import com.composables.icons.lucide.Trash2
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * One panel for everything about an add-on. Without an [addon] it asks for an address, and turns into the new add-on
 * once that is installed, so the next press says who uses it.
 */
@Composable
internal fun AddonPanel(
    addon: InstalledAddon?,
    profiles: Profiles,
    onInstall: (AddonId) -> Unit,
    onConfigure: (InstalledAddon) -> Unit,
    onMove: ((AddonId) -> Unit)?,
    onRemove: (InstalledAddon) -> Unit,
    onClose: () -> Unit,
) {
    val store = koinInject<AddonStore>()
    val scope = rememberCoroutineScope()
    val panel = remember { DodoPanelState() }

    fun close(then: () -> Unit = {}) {
        scope.launch {
            panel.hide()
            onClose()
            then()
        }
    }
    DodoPanel(
        onDismissRequest = { close() },
        state = panel,
        modifier = Modifier.testTag("addon-panel"),
    ) {
        key(addon?.id) {
            DodoScreenFocus {
                val spacing = DodoDimens.spacing
                ProvideFocusScrollMargin {
                    Column(
                        Modifier
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(start = spacing.l, end = spacing.l, bottom = spacing.l),
                        verticalArrangement = Arrangement.spacedBy(spacing.m),
                    ) {
                        when {
                            addon == null -> {
                                DodoText(text = stringResource(Res.string.addons_install), style = DodoTheme.typography.title)
                                AddonAddressForm(
                                    find = store::find,
                                    confirm = stringResource(Res.string.setup_addon_install),
                                    onFind = { found ->
                                        profiles.active?.let { active -> scope.launch { onInstall(store.install(active.id, found)) } }
                                    },
                                )
                            }

                            else -> {
                                Header(addon, store)
                                Users(addon, profiles, store)
                                Actions(
                                    addon = addon,
                                    store = store,
                                    shared = profiles.all.size > 1,
                                    onMove = onMove?.let { move -> { close { move(addon.id) } } },
                                    onConfigure = { onConfigure(addon) },
                                    onRemove = { close { onRemove(addon) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(
    addon: InstalledAddon,
    store: AddonStore,
) {
    val silence = store.silence(addon)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        DodoAddonLogo(addon.manifest.logo)
        Column {
            DodoText(text = addon.manifest.name, style = DodoTheme.typography.title, maxLines = 1)
            DodoText(
                text = silence?.silenceText() ?: addon.manifest.offerText(),
                style = DodoTheme.typography.bodySmall,
                color = if (silence == null) DodoTheme.colors.onSurfaceVariant else DodoTheme.colors.error,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Users(
    addon: InstalledAddon,
    profiles: Profiles,
    store: AddonStore,
) {
    val scope = rememberCoroutineScope()
    val only = profiles.all.singleOrNull()
    if (only != null) {
        DodoSwitchRow(
            title = stringResource(Res.string.addons_active),
            checked = only.id in addon.users,
            onCheckedChange = { scope.launch { store.setUsed(only.id, addon.id, it) } },
            modifier = Modifier.screenFocus("active", initial = true).testTag("addon-active"),
        )
        return
    }
    DodoText(text = stringResource(Res.string.addons_users), style = DodoTheme.typography.label, color = DodoTheme.colors.onSurfaceVariant)
    FlowRow(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        profiles.all.forEach { profile ->
            DodoUserToggle(
                name = profile.name,
                icon = profile.avatar.symbol.icon,
                tone = profile.avatar.color.tone,
                checked = profile.id in addon.users,
                onCheckedChange = { scope.launch { store.setUsed(profile.id, addon.id, it) } },
                modifier =
                    Modifier
                        .screenFocus("user-${profile.id.value}", initial = profile == profiles.active)
                        .testTag("addon-user-${profile.id.value}"),
            )
        }
    }
}

@Composable
private fun Actions(
    addon: InstalledAddon,
    store: AddonStore,
    shared: Boolean,
    onMove: (() -> Unit)?,
    onConfigure: () -> Unit,
    onRemove: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var trying by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        if (addon.failingSince != null) {
            Action(
                "retry",
                stringResource(if (trying) Res.string.common_loading else Res.string.common_try_again),
                Lucide.RefreshCw,
            ) {
                if (!trying) {
                    trying = true
                    scope.launch {
                        try {
                            store.retry(addon)
                        } catch (_: RequestError) {
                            // The line at the top still says so.
                        }
                        trying = false
                    }
                }
            }
        }
        if (onMove != null) Action("move", stringResource(Res.string.addons_move), Lucide.ArrowUpDown, onMove)
        if (addon.manifest.isConfigurable) {
            Action("setup", stringResource(Res.string.addons_configure), Lucide.Settings2, onConfigure)
        }
        Action(
            "remove",
            stringResource(if (shared) Res.string.addons_remove_for_all else Res.string.addons_remove),
            Lucide.Trash2,
            onRemove,
        )
    }
}

@Composable
private fun Action(
    id: String,
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    DodoListItem(
        title = title,
        onClick = onClick,
        leading = { DodoIcon(icon, contentDescription = null) },
        modifier = Modifier.screenFocus(id).testTag("addon-$id"),
    )
}
