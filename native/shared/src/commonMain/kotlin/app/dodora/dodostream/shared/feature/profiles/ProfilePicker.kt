package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoGlowPage
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.profiles_locked
import app.dodora.dodostream.core.designsystem.resources.profiles_picker_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/** Asks who is watching. The last one has the focus, and the page takes the color of whoever has it. */
@Composable
internal fun ProfilePicker(
    profiles: Profiles,
    onChoose: (Profile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val last = profiles.byLastUse.first()
    var focused by remember { mutableStateOf<ProfileId?>(null) }
    val compact = DodoTheme.windowSizeClass.usesCompactCards
    val spacing = DodoDimens.spacing
    val typography = DodoTheme.typography
    DodoGlowPage(tone = (profiles.all.firstOrNull { it.id == focused } ?: last).avatar.color.tone, modifier = modifier) {
        DodoScreenFocus {
            ProvideFocusScrollMargin {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(spacing.l)
                            .testTag("profile-picker"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    DodoText(
                        text = stringResource(Res.string.profiles_picker_title),
                        style = (if (compact) typography.headline else typography.display).copy(textAlign = TextAlign.Center),
                    )
                    Spacer(Modifier.height(DodoDimens.profiles.pickerGap))
                    val gap = if (compact) spacing.l else DodoDimens.profiles.pickerGap
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        profiles.all.forEach { profile ->
                            Person(
                                profile = profile,
                                highlighted = profile.id == focused,
                                dimmed = focused != null && profile.id != focused,
                                compact = compact,
                                onClick = { onChoose(profile) },
                                modifier =
                                    Modifier
                                        .onFocusChanged {
                                            if (it.hasFocus) {
                                                focused = profile.id
                                            } else if (focused == profile.id) {
                                                focused = null
                                            }
                                        }.screenFocus("profile-${profile.id.value}", initial = profile == last)
                                        .testTag("profile-${profile.id.value}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Person(
    profile: Profile,
    highlighted: Boolean,
    dimmed: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val dimens = DodoDimens.profiles
    val size = if (compact) dimens.pickerAvatarCompact else dimens.pickerAvatar
    Column(
        modifier.width(size + dimens.pickerNameRoom),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        DodoAvatar(
            icon = profile.avatar.symbol.icon,
            contentDescription = if (profile.locked) stringResource(Res.string.profiles_locked, profile.name) else profile.name,
            tone = profile.avatar.color.tone,
            size = size,
            dimmed = dimmed,
            onClick = onClick,
        )
        // The avatar says all of it already.
        Row(
            Modifier.clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            DodoText(
                text = profile.name,
                style = DodoTheme.typography.title,
                color = if (highlighted) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (profile.locked) {
                DodoIcon(Lucide.Lock, contentDescription = null, tint = colors.onSurfaceVariant, size = DodoDimens.iconSizes.small)
            }
        }
    }
}
