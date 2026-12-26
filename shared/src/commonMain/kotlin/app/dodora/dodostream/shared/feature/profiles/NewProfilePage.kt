package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.profiles_create
import app.dodora.dodostream.core.designsystem.resources.profiles_new_title
import app.dodora.dodostream.core.designsystem.resources.setup_continue
import app.dodora.dodostream.core.model.profile.Avatar
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Creates one more profile and changes over to it. When there are add-ons, [onNext] first asks which it uses. */
@Composable
internal fun NewProfilePage(
    taken: List<Avatar>,
    onNext: (name: String, avatar: Avatar) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profiles = koinInject<ProfileStore>()
    val installed by koinInject<AddonStore>().installed.collectAsStateWithLifecycle(null)
    val addons = installed ?: return
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    ProfileForm(
        title = stringResource(Res.string.profiles_new_title),
        confirm = stringResource(if (addons.isEmpty()) Res.string.profiles_create else Res.string.setup_continue),
        taken = taken,
        onBack = onBack,
        onConfirm = { name, avatar ->
            if (addons.isNotEmpty()) {
                onNext(name, avatar)
            } else if (!creating) {
                creating = true
                scope.launch { profiles.create(name, avatar) }
            }
        },
        modifier = modifier,
    )
}
