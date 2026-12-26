package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.dodora.dodostream.core.designsystem.component.DodoAvatarEditButton
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoTextField
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.avatar_change
import app.dodora.dodostream.core.designsystem.resources.setup_name_field
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.shared.feature.setup.FormPage
import org.jetbrains.compose.resources.stringResource

/**
 * Asks for name and avatar of a profile. A new one has an avatar nobody has yet, so a name is enough; pressing it opens
 * the choice. [taken] are the avatars of the others. [current] is the profile that is changed.
 */
@Composable
internal fun ProfileForm(
    title: String,
    confirm: String,
    taken: List<Avatar>,
    onConfirm: (name: String, avatar: Avatar) -> Unit,
    modifier: Modifier = Modifier,
    step: String? = null,
    current: Profile? = null,
    beside: (@Composable (Modifier) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val name = rememberTextFieldState(current?.name.orEmpty())
    var avatarKey by rememberSaveable { mutableStateOf((current?.avatar ?: Avatar.unlike(taken)).key) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val avatar = Avatar.stored(avatarKey)
    val hasName by remember { derivedStateOf { name.text.isNotBlank() } }
    val submit = { if (hasName) onConfirm(name.text.toString().trim(), avatar) }
    FormPage(
        title = title,
        step = step,
        beside = beside,
        onBack = onBack,
        modifier = modifier.testTag("profile-form"),
        picture = {
            DodoAvatarEditButton(
                icon = avatar.symbol.icon,
                tone = avatar.color.tone,
                contentDescription =
                    stringResource(Res.string.avatar_change, stringResource(avatar.symbol.label), stringResource(avatar.color.label)),
                onClick = { choosing = true },
                modifier = Modifier.screenFocus("avatar").testTag("profile-form-avatar"),
            )
        },
    ) {
        DodoTextField(
            state = name,
            placeholder = stringResource(Res.string.setup_name_field),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            onSubmit = submit,
            modifier = Modifier.screenFocus("name", initial = true).testTag("profile-form-name"),
        )
        DodoButton(
            text = confirm,
            onClick = submit,
            enabled = hasName,
            modifier = Modifier.fillMaxWidth().screenFocus("confirm").testTag("profile-form-confirm"),
        )
    }
    if (choosing) AvatarPanel(avatar = avatar, onChange = { avatarKey = it.key }, onClose = { choosing = false })
}
