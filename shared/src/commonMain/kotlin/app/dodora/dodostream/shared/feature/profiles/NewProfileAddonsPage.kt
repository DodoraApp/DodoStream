package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.component.DodoAddonLogo
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_for
import app.dodora.dodostream.core.designsystem.resources.avatar_done
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.shared.feature.addons.offerStatus
import app.dodora.dodostream.shared.feature.setup.FormPage
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The second page of a new profile, when there are add-ons already: which of them it uses. Those of [creator] are on, so
 * most people only confirm. The profile exists from then on.
 */
@Composable
internal fun NewProfileAddonsPage(
    name: String,
    avatar: Avatar,
    creator: ProfileId,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<AddonStore>()
    val profiles = koinInject<ProfileStore>()
    val scope = rememberCoroutineScope()
    val installed by store.installed.collectAsStateWithLifecycle(null)
    val addons = installed ?: return
    // Only what differs from the suggestion.
    var changed by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var creating by remember { mutableStateOf(false) }
    val used = addons.filter { (creator in it.users) != (it.id.value in changed) }.map { it.id }
    FormPage(
        onBack = onBack,
        title = stringResource(Res.string.addons_for, name),
        picture = {
            DodoAvatar(
                icon = avatar.symbol.icon,
                contentDescription = null,
                tone = avatar.color.tone,
                size = DodoDimens.profiles.formLogo,
            )
        },
        modifier = modifier.testTag("profile-addons"),
    ) {
        addons.forEachIndexed { index, addon ->
            val id = addon.id.value
            DodoSwitchRow(
                title = addon.manifest.name,
                description = addon.manifest.offerStatus().text(),
                checked = addon.id in used,
                onCheckedChange = { changed = if (id in changed) changed - id else changed + id },
                leading = { DodoAddonLogo(addon.manifest.logo) },
                modifier = Modifier.screenFocus("addon-$id", initial = index == 0).testTag("profile-addon-$id"),
            )
        }
        DodoButton(
            text = stringResource(Res.string.avatar_done),
            onClick = {
                if (!creating) {
                    creating = true
                    scope.launch {
                        // The new profile closes this page.
                        withContext(NonCancellable) {
                            val profile = profiles.create(name, avatar)
                            used.forEach { store.setUsed(profile, it, true) }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().screenFocus("done").testTag("profile-addons-done"),
        )
    }
}
