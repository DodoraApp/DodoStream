package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoBadge
import app.dodora.dodostream.core.designsystem.component.DodoBadgeTone
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoChip
import app.dodora.dodostream.core.designsystem.component.DodoChipRow
import app.dodora.dodostream.core.designsystem.component.DodoCircularProgress
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoIconButton
import app.dodora.dodostream.core.designsystem.component.DodoIconButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoLinearProgress
import app.dodora.dodostream.core.designsystem.component.DodoLinearProgressIndeterminate
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoMediaRailSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoMetaRow
import app.dodora.dodostream.core.designsystem.component.DodoOverflowMenu
import app.dodora.dodostream.core.designsystem.component.DodoSearchField
import app.dodora.dodostream.core.designsystem.component.DodoSegmentedControl
import app.dodora.dodostream.core.designsystem.component.DodoSliderRow
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoTextField
import app.dodora.dodostream.core.designsystem.component.DodoValueRow
import app.dodora.dodostream.core.designsystem.component.LoadingIndicator
import app.dodora.dodostream.core.designsystem.component.ProvideSkeletonPulse
import app.dodora.dodostream.core.designsystem.component.SectionLabel
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_loading
import app.dodora.dodostream.core.designsystem.resources.common_more_options
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.BookmarkCheck
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Star
import org.jetbrains.compose.resources.stringResource

/** The four button variants, a disabled, an icon and a loading one, the icon buttons and the standard overflow menu. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ButtonSamples() {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        DodoButton(text = "Primary", onClick = {})
        DodoButton(text = "Secondary", onClick = {}, variant = DodoButtonVariant.Secondary)
        DodoButton(text = "Tertiary", onClick = {}, variant = DodoButtonVariant.Tertiary)
        DodoButton(text = "Destructive", onClick = {}, variant = DodoButtonVariant.Destructive)
        DodoButton(text = "Disabled", onClick = {}, enabled = false)
        DodoButton(text = "With icon", onClick = {}, icon = Lucide.Play)
        DodoButton(
            text = "Loading",
            onClick = {},
            variant = DodoButtonVariant.Secondary,
            loading = true,
        )
        var saved by rememberSaveable { mutableStateOf(true) }
        DodoIconButton(
            icon = if (saved) Lucide.BookmarkCheck else Lucide.Bookmark,
            contentDescription = "Toggle",
            onClick = { saved = !saved },
            variant = DodoIconButtonVariant.Tonal,
            selected = saved,
            modifier = Modifier.testTag("gallery-toggle"),
        )
        DodoIconButton(
            icon = Lucide.Settings,
            contentDescription = "Setting rows",
            onClick = {},
            variant = DodoIconButtonVariant.Tonal,
        )
        DodoOverflowMenu(
            contentDescription = stringResource(Res.string.common_more_options),
            items =
                listOf(
                    DodoMenuItem(label = "First action", onClick = {}),
                    DodoMenuItem(label = "Second action", onClick = {}),
                    DodoMenuItem(label = "Destructive action", onClick = {}, destructive = true),
                ),
        )
    }
}

/** Badges and a fact line, chips in every state, a scrolling chip row and a segmented control. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectionSamples(contentPadding: PaddingValues) {
    var selectedChip by rememberSaveable { mutableIntStateOf(0) }
    var rowChip by rememberSaveable { mutableIntStateOf(1) }
    var segment by rememberSaveable { mutableIntStateOf(0) }
    val inset = Modifier.padding(contentPadding)
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        SectionLabel(text = "Static label", modifier = inset)
        DodoMetaRow(
            facts = listOf("2024", "2 h 14 min", "Genre"),
            badges = listOf("4K", "HDR"),
            modifier = inset,
        )
        Row(inset, horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
            DodoBadge(text = "New", tone = DodoBadgeTone.Accent)
            DodoBadge(text = "8.4", icon = Lucide.Star)
        }
        FlowRow(
            modifier = inset,
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        ) {
            DodoChip(text = "Selected", selected = selectedChip == 0, onClick = { selectedChip = 0 })
            DodoChip(
                text = "Unselected",
                selected = selectedChip == 1,
                onClick = { selectedChip = 1 },
            )
            DodoChip(text = "Disabled", onClick = {}, enabled = false)
        }
        DodoChipRow(
            options = (1..CHIP_ROW_SIZE).map { "Season $it" },
            selectedIndex = rowChip,
            onSelectedIndexChange = { rowChip = it },
            contentPadding = contentPadding,
            modifier = Modifier.testTag("gallery-chip-row"),
        )
        DodoSegmentedControl(
            options =
                listOf(
                    "First",
                    "Second",
                    "Third",
                ),
            selectedIndex = segment,
            onSelectedIndexChange = { segment = it },
            modifier = inset.testTag("gallery-segments"),
        )
    }
}

private const val CHIP_ROW_SIZE = 12

/** Switch rows (on, disabled), a value row and a slider row; each row is one focus target. */
@Composable
internal fun SettingRowSamples() {
    var on by rememberSaveable { mutableStateOf(true) }
    var value by rememberSaveable { mutableFloatStateOf(2f) }
    Column(Modifier.fillMaxWidth()) {
        DodoSwitchRow(
            title = "Switch row",
            description = "Supporting text under the title",
            checked = on,
            onCheckedChange = { on = it },
            modifier = Modifier.testTag("gallery-switch"),
        )
        DodoValueRow(
            title = "Value row",
            value = "Option A",
            onClick = {},
        )
        DodoSwitchRow(title = "Disabled switch row", checked = false, onCheckedChange = {}, enabled = false)
        DodoSliderRow(
            title = "Slider row",
            value = value,
            onValueChange = { value = it },
            valueRange = 0f..4f,
            steps = 3,
            valueLabel = "Value ${value.toInt()}",
            modifier = Modifier.testTag("gallery-slider"),
        )
    }
}

/** A plain field, the search field with its clear button and a field in its error state. */
@Composable
internal fun FieldSamples() {
    val plain = rememberTextFieldState()
    val search = rememberTextFieldState()
    val error = rememberTextFieldState()
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        DodoTextField(state = plain, placeholder = "Text field")
        DodoSearchField(
            state = search,
            placeholder = "Field with icon",
            onSearch = {},
            modifier = Modifier.testTag("gallery-search"),
        )
        DodoTextField(
            state = error,
            placeholder = "Field in error state",
            supportingText = "Supporting text explains the problem",
            isError = true,
        )
    }
}

/** List rows: plain, selected, disabled and with an overflow menu. */
@Composable
internal fun ListSamples() {
    var selected by rememberSaveable { mutableIntStateOf(1) }
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        DodoListItem(
            title = "List row",
            description = "Supporting text",
            selected = selected == 0,
            onClick = { selected = 0 },
            leading = { DodoIcon(imageVector = Lucide.Settings, contentDescription = null, tint = DodoTheme.colors.primary) },
        )
        DodoListItem(title = "Selected row", selected = selected == 1, onClick = { selected = 1 })
        DodoListItem(title = "Disabled row", onClick = {}, enabled = false)
        DodoListItem(
            title = "Row with overflow menu",
            onClick = {},
            action = {
                DodoOverflowMenu(
                    contentDescription = stringResource(Res.string.common_more_options),
                    items =
                        listOf(
                            DodoMenuItem(label = "First action", onClick = {}),
                            DodoMenuItem(label = "Destructive action", onClick = {}, destructive = true),
                        ),
                )
            },
        )
    }
}

/** Progress, the pulsing loading mark and the shared-pulse skeletons. The skeleton rail runs to the screen edge like a real one; the rest keeps the page [margin]. */
@Composable
internal fun FeedbackSamples(margin: PaddingValues) {
    val loading = stringResource(Res.string.common_loading)
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        Column(Modifier.padding(margin), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
            DodoText(
                text = "Linear progress",
                style = DodoTheme.typography.label,
                color = DodoTheme.colors.onSurfaceVariant,
            )
            DodoLinearProgress(progress = 0.4f, modifier = Modifier.fillMaxWidth())
            DodoText(
                text = "Indeterminate",
                style = DodoTheme.typography.label,
                color = DodoTheme.colors.onSurfaceVariant,
            )
            DodoLinearProgressIndeterminate(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l), verticalAlignment = Alignment.CenterVertically) {
                DodoCircularProgress(contentDescription = loading)
                LoadingIndicator(contentDescription = loading)
                DodoText(
                    text = "Spinner and loading mark",
                    style = DodoTheme.typography.body,
                    color = DodoTheme.colors.onSurfaceVariant,
                )
            }
            DodoText(
                text = "Skeletons share one pulse",
                style = DodoTheme.typography.label,
                color = DodoTheme.colors.onSurfaceVariant,
            )
        }
        ProvideSkeletonPulse { DodoMediaRailSkeleton(contentPadding = margin) }
    }
}
