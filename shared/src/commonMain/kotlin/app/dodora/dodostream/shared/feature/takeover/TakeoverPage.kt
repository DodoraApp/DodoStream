package app.dodora.dodostream.shared.feature.takeover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import app.dodora.dodostream.core.data.legacy.TakenProfile
import app.dodora.dodostream.core.data.legacy.TakeoverReport
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoLogo
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_title
import app.dodora.dodostream.core.designsystem.resources.home_my_list
import app.dodora.dodostream.core.designsystem.resources.navigation_settings
import app.dodora.dodostream.core.designsystem.resources.profiles_title
import app.dodora.dodostream.core.designsystem.resources.setup_continue
import app.dodora.dodostream.core.designsystem.resources.takeover_addons_damaged
import app.dodora.dodostream.core.designsystem.resources.takeover_failed_text
import app.dodora.dodostream.core.designsystem.resources.takeover_failed_title
import app.dodora.dodostream.core.designsystem.resources.takeover_history
import app.dodora.dodostream.core.designsystem.resources.takeover_left
import app.dodora.dodostream.core.designsystem.resources.takeover_moved
import app.dodora.dodostream.core.designsystem.resources.takeover_pin
import app.dodora.dodostream.core.designsystem.resources.takeover_services
import app.dodora.dodostream.core.designsystem.resources.takeover_sign_ins
import app.dodora.dodostream.core.designsystem.resources.takeover_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.feature.profiles.icon
import app.dodora.dodostream.shared.feature.profiles.tone
import app.dodora.dodostream.shared.feature.setup.FormPage
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.jetbrains.compose.resources.stringResource

/**
 * The first page after the update from the old app (up to 0.12): what came along and what did not. With the remote nothing
 * scrolls here, so long lists are cut and the button always shows.
 */
@Composable
internal fun TakeoverPage(
    report: TakeoverReport,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = DodoDimens.spacing
    val narrow = DodoTheme.windowSizeClass.usesTabBar
    DodoScreenFocus {
        Column(
            modifier.fillMaxSize().safeDrawingPadding().padding(spacing.l).testTag("takeover"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.l, Alignment.CenterVertically),
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.l),
            ) {
                DodoText(
                    stringResource(Res.string.takeover_title),
                    style = DodoTheme.typography.headline.copy(textAlign = TextAlign.Center),
                )
                if (narrow) {
                    val card = Modifier.widthIn(max = DodoDimens.profiles.formWidth).fillMaxWidth()
                    Moved(report, card)
                    Left(report, card)
                } else {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
                        val card = Modifier.width(DodoDimens.profiles.formWidth).fillMaxHeight()
                        Moved(report, card)
                        Left(report, card)
                    }
                }
            }
            ContinueButton(onContinue)
        }
    }
}

/** The old app was here, but its data is damaged. The setup follows. */
@Composable
internal fun TakeoverFailedPage(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DodoScreenFocus {
        FormPage(
            title = stringResource(Res.string.takeover_failed_title),
            picture = { DodoLogo(Modifier.size(DodoDimens.profiles.formLogo)) },
            modifier = modifier.testTag("takeover-failed"),
        ) {
            DodoText(
                stringResource(Res.string.takeover_failed_text),
                Modifier.fillMaxWidth(),
                style = DodoTheme.typography.body.copy(textAlign = TextAlign.Center),
                color = DodoTheme.colors.onSurfaceVariant,
            )
            ContinueButton(onContinue)
        }
    }
}

@Composable
private fun ContinueButton(onClick: () -> Unit) {
    DodoButton(
        stringResource(Res.string.setup_continue),
        onClick = onClick,
        modifier =
            Modifier
                .widthIn(max = DodoDimens.profiles.formWidth)
                .fillMaxWidth()
                .screenFocus("takeover-continue", initial = true)
                .testTag("takeover-continue"),
    )
}

@Composable
private fun Moved(
    report: TakeoverReport,
    modifier: Modifier = Modifier,
) = Card(stringResource(Res.string.takeover_moved), modifier) {
    Line(stringResource(Res.string.profiles_title), moved = true, count = report.profiles.size)
    if (report.profiles.size <= AVATARS) People(report.profiles) else Note(report.profiles.joinToString { it.name })
    val shortened = report.profiles.filter { it.pinShortened }
    if (shortened.isNotEmpty()) Note(stringResource(Res.string.takeover_pin, shortened.joinToString { it.name }))
    if (report.addons.isNotEmpty()) {
        Line(stringResource(Res.string.addons_title), moved = true, count = report.addons.size)
        Note(report.addons.joinToString())
    }
}

@Composable
private fun Left(
    report: TakeoverReport,
    modifier: Modifier = Modifier,
) = Card(stringResource(Res.string.takeover_left), modifier) {
    Line(stringResource(Res.string.takeover_history), moved = false)
    Line(stringResource(Res.string.home_my_list), moved = false)
    Line(stringResource(Res.string.navigation_settings), moved = false)
    Line(stringResource(Res.string.takeover_sign_ins), moved = false)
    if (report.addonsUnreadable || report.lostAddons.isNotEmpty()) {
        Line(stringResource(Res.string.takeover_addons_damaged), moved = false)
        if (report.lostAddons.isNotEmpty()) Note(report.lostAddons.joinToString())
    }
    Note(stringResource(Res.string.takeover_services))
}

@Composable
private fun Card(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = DodoDimens.spacing
    Column(
        modifier
            .background(DodoTheme.colors.surfaceContainer, RoundedCornerShape(DodoDimens.borderRadii.l))
            .padding(spacing.l),
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        DodoText(title, style = DodoTheme.typography.title)
        content()
    }
}

@Composable
private fun Line(
    text: String,
    moved: Boolean,
    count: Int? = null,
) {
    val colors = DodoTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        DodoIcon(
            if (moved) Lucide.Check else Lucide.X,
            contentDescription = null,
            tint = if (moved) colors.primary else colors.onSurfaceVariant,
            size = DodoDimens.iconSizes.small,
        )
        DodoText(text)
        if (count != null) DodoText(count.toString(), color = colors.onSurfaceVariant)
    }
}

@Composable
private fun Note(text: String) =
    DodoText(text, style = DodoTheme.typography.bodySmall, color = DodoTheme.colors.onSurfaceVariant, maxLines = NOTE_LINES)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun People(profiles: List<TakenProfile>) {
    val spacing = DodoDimens.spacing
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        profiles.forEach { profile ->
            Column(
                Modifier.width(DodoDimens.addons.userOptionWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                DodoAvatar(profile.look.symbol.icon, contentDescription = null, tone = profile.look.color.tone)
                DodoText(profile.name, style = DodoTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

private const val NOTE_LINES = 3

/** How many fit into one line on a TV. More are named only. */
private const val AVATARS = 4
