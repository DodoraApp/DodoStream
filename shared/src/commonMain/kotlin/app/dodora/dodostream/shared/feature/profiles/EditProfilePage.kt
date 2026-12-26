package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_save
import app.dodora.dodostream.core.designsystem.resources.profile_edit_title
import app.dodora.dodostream.core.model.profile.Profile
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Changes name and avatar of [profile]. Leaving the page without saving keeps both. */
@Composable
internal fun EditProfilePage(
    profile: Profile,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profiles = koinInject<ProfileStore>()
    val scope = rememberCoroutineScope()
    ProfileForm(
        title = stringResource(Res.string.profile_edit_title),
        confirm = stringResource(Res.string.addons_save),
        taken = emptyList(),
        current = profile,
        onBack = onDone,
        onConfirm = { name, avatar ->
            scope.launch {
                profiles.edit(profile.id, name, avatar)
                onDone()
            }
        },
        modifier = modifier,
    )
}
