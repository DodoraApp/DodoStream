package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoSymbolOption
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoToneOption
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.avatar_color
import app.dodora.dodostream.core.designsystem.resources.avatar_done
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol
import app.dodora.dodostream.core.designsystem.resources.avatar_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The choice of color and symbol. Every press shows at once, here and on the page behind. */
@Composable
internal fun AvatarPanel(
    avatar: Avatar,
    onChange: (Avatar) -> Unit,
    onClose: () -> Unit,
) {
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch {
            panel.hide()
            onClose()
        }
    }
    val spacing = DodoDimens.spacing
    DodoPanel(onDismissRequest = close, state = panel) {
        DodoScreenFocus {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = spacing.l, end = spacing.l, bottom = spacing.l),
                verticalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                    DodoAvatar(
                        icon = avatar.symbol.icon,
                        contentDescription = null,
                        tone = avatar.color.tone,
                        size = DodoDimens.profiles.panelAvatar,
                    )
                    DodoText(text = stringResource(Res.string.avatar_title), style = DodoTheme.typography.title)
                }
                GroupLabel(Res.string.avatar_color)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AvatarColor.entries.forEach { color ->
                        DodoToneOption(
                            tone = color.tone,
                            selected = color == avatar.color,
                            contentDescription = stringResource(color.label),
                            onClick = { onChange(avatar.copy(color = color)) },
                            modifier = Modifier.screenFocus("color-${color.key}").testTag("avatar-color-${color.key}"),
                        )
                    }
                }
                GroupLabel(Res.string.avatar_symbol)
                AvatarSymbol.entries.chunked(SYMBOLS_PER_ROW).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                        row.forEach { symbol ->
                            DodoSymbolOption(
                                icon = symbol.icon,
                                tone = avatar.color.tone,
                                selected = symbol == avatar.symbol,
                                contentDescription = stringResource(symbol.label),
                                onClick = { onChange(avatar.copy(symbol = symbol)) },
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .screenFocus("symbol-${symbol.key}", initial = symbol == avatar.symbol)
                                        .testTag("avatar-symbol-${symbol.key}"),
                            )
                        }
                    }
                }
                DodoButton(
                    text = stringResource(Res.string.avatar_done),
                    onClick = close,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.s)
                            .screenFocus("done")
                            .testTag("avatar-done"),
                )
            }
        }
    }
}

@Composable
private fun GroupLabel(text: StringResource) {
    DodoText(
        text = stringResource(text),
        style = DodoTheme.typography.label,
        color = DodoTheme.colors.onSurfaceVariant,
        modifier = Modifier.padding(top = DodoDimens.spacing.s),
    )
}

private const val SYMBOLS_PER_ROW = 6
