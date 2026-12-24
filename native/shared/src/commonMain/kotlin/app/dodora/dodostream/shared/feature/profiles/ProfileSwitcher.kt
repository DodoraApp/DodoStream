package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.profiles_add
import app.dodora.dodostream.core.designsystem.resources.profiles_locked
import app.dodora.dodostream.core.designsystem.resources.profiles_switch
import app.dodora.dodostream.core.designsystem.resources.profiles_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import org.jetbrains.compose.resources.stringResource

/** The avatar in the navigation. It opens the switcher. */
@Composable
internal fun ProfileButton(
    profile: Profile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DodoAvatar(
        icon = profile.avatar.symbol.icon,
        contentDescription = stringResource(Res.string.profiles_switch, profile.name),
        tone = profile.avatar.color.tone,
        onClick = onClick,
        modifier = modifier.testTag("nav-profile"),
    )
}

/**
 * The content of the panel behind the avatar. Focus waits on the one who watched before, so two people change over
 * with two presses.
 */
@Composable
internal fun ProfileSwitcher(
    profiles: Profiles,
    onChoose: (Profile) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = profiles.active
    val previous = profiles.byLastUse.firstOrNull { it.id != active?.id }
    val spacing = DodoDimens.spacing
    ProvideFocusScrollMargin {
        Column(
            modifier.verticalScroll(rememberScrollState()).padding(start = spacing.l, end = spacing.l, bottom = spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            DodoText(
                text = stringResource(Res.string.profiles_title),
                style = DodoTheme.typography.title,
                modifier = Modifier.padding(bottom = spacing.s),
            )
            profiles.all.forEach { profile ->
                DodoListItem(
                    title = profile.name,
                    onClick = { onChoose(profile) },
                    selected = profile.id == active?.id,
                    leading = {
                        DodoAvatar(icon = profile.avatar.symbol.icon, contentDescription = null, tone = profile.avatar.color.tone)
                    },
                    trailing =
                        if (profile.locked) {
                            {
                                DodoIcon(
                                    Lucide.Lock,
                                    contentDescription = stringResource(Res.string.profiles_locked, profile.name),
                                    tint = DodoTheme.colors.onSurfaceVariant,
                                    size = DodoDimens.iconSizes.small,
                                )
                            }
                        } else {
                            null
                        },
                    modifier =
                        Modifier
                            .screenFocus("profile-${profile.id.value}", initial = profile == previous)
                            .testTag("switch-${profile.id.value}"),
                )
            }
            Spacer(Modifier)
            DodoListItem(
                title = stringResource(Res.string.profiles_add),
                onClick = onAdd,
                leading = { DodoAvatar(icon = Lucide.Plus, contentDescription = null) },
                modifier = Modifier.screenFocus("add", initial = previous == null).testTag("switch-add"),
            )
        }
    }
}
