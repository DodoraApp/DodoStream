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
import app.dodora.dodostream.core.designsystem.resources.gallery_button_destructive
import app.dodora.dodostream.core.designsystem.resources.gallery_button_disabled
import app.dodora.dodostream.core.designsystem.resources.gallery_button_icon
import app.dodora.dodostream.core.designsystem.resources.gallery_button_loading
import app.dodora.dodostream.core.designsystem.resources.gallery_button_primary
import app.dodora.dodostream.core.designsystem.resources.gallery_button_secondary
import app.dodora.dodostream.core.designsystem.resources.gallery_button_tertiary
import app.dodora.dodostream.core.designsystem.resources.gallery_button_toggle
import app.dodora.dodostream.core.designsystem.resources.gallery_card_badge
import app.dodora.dodostream.core.designsystem.resources.gallery_chip_disabled
import app.dodora.dodostream.core.designsystem.resources.gallery_chip_season
import app.dodora.dodostream.core.designsystem.resources.gallery_chip_selected
import app.dodora.dodostream.core.designsystem.resources.gallery_chip_static
import app.dodora.dodostream.core.designsystem.resources.gallery_chip_unselected
import app.dodora.dodostream.core.designsystem.resources.gallery_fact_genre
import app.dodora.dodostream.core.designsystem.resources.gallery_fact_runtime
import app.dodora.dodostream.core.designsystem.resources.gallery_feedback_indeterminate
import app.dodora.dodostream.core.designsystem.resources.gallery_feedback_linear
import app.dodora.dodostream.core.designsystem.resources.gallery_feedback_loading
import app.dodora.dodostream.core.designsystem.resources.gallery_feedback_skeleton
import app.dodora.dodostream.core.designsystem.resources.gallery_field_error
import app.dodora.dodostream.core.designsystem.resources.gallery_field_error_hint
import app.dodora.dodostream.core.designsystem.resources.gallery_field_plain
import app.dodora.dodostream.core.designsystem.resources.gallery_field_search
import app.dodora.dodostream.core.designsystem.resources.gallery_list_disabled
import app.dodora.dodostream.core.designsystem.resources.gallery_list_overflow
import app.dodora.dodostream.core.designsystem.resources.gallery_list_row
import app.dodora.dodostream.core.designsystem.resources.gallery_list_selected
import app.dodora.dodostream.core.designsystem.resources.gallery_list_supporting
import app.dodora.dodostream.core.designsystem.resources.gallery_menu_destructive
import app.dodora.dodostream.core.designsystem.resources.gallery_menu_first
import app.dodora.dodostream.core.designsystem.resources.gallery_menu_second
import app.dodora.dodostream.core.designsystem.resources.gallery_option_a
import app.dodora.dodostream.core.designsystem.resources.gallery_section_settings
import app.dodora.dodostream.core.designsystem.resources.gallery_segment_first
import app.dodora.dodostream.core.designsystem.resources.gallery_segment_second
import app.dodora.dodostream.core.designsystem.resources.gallery_segment_third
import app.dodora.dodostream.core.designsystem.resources.gallery_slider_title
import app.dodora.dodostream.core.designsystem.resources.gallery_slider_value
import app.dodora.dodostream.core.designsystem.resources.gallery_switch_description
import app.dodora.dodostream.core.designsystem.resources.gallery_switch_disabled
import app.dodora.dodostream.core.designsystem.resources.gallery_switch_title
import app.dodora.dodostream.core.designsystem.resources.gallery_value_title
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
        DodoButton(text = stringResource(Res.string.gallery_button_primary), onClick = {})
        DodoButton(text = stringResource(Res.string.gallery_button_secondary), onClick = {}, variant = DodoButtonVariant.Secondary)
        DodoButton(text = stringResource(Res.string.gallery_button_tertiary), onClick = {}, variant = DodoButtonVariant.Tertiary)
        DodoButton(text = stringResource(Res.string.gallery_button_destructive), onClick = {}, variant = DodoButtonVariant.Destructive)
        DodoButton(text = stringResource(Res.string.gallery_button_disabled), onClick = {}, enabled = false)
        DodoButton(text = stringResource(Res.string.gallery_button_icon), onClick = {}, icon = Lucide.Play)
        DodoButton(
            text = stringResource(Res.string.gallery_button_loading),
            onClick = {},
            variant = DodoButtonVariant.Secondary,
            loading = true,
        )
        var saved by rememberSaveable { mutableStateOf(true) }
        DodoIconButton(
            icon = if (saved) Lucide.BookmarkCheck else Lucide.Bookmark,
            contentDescription = stringResource(Res.string.gallery_button_toggle),
            onClick = { saved = !saved },
            variant = DodoIconButtonVariant.Tonal,
            selected = saved,
            modifier = Modifier.testTag("gallery-toggle"),
        )
        DodoIconButton(
            icon = Lucide.Settings,
            contentDescription = stringResource(Res.string.gallery_section_settings),
            onClick = {},
            variant = DodoIconButtonVariant.Tonal,
        )
        DodoOverflowMenu(
            contentDescription = stringResource(Res.string.common_more_options),
            items =
                listOf(
                    DodoMenuItem(label = stringResource(Res.string.gallery_menu_first), onClick = {}),
                    DodoMenuItem(label = stringResource(Res.string.gallery_menu_second), onClick = {}),
                    DodoMenuItem(label = stringResource(Res.string.gallery_menu_destructive), onClick = {}, destructive = true),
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
        SectionLabel(text = stringResource(Res.string.gallery_chip_static), modifier = inset)
        DodoMetaRow(
            facts = listOf("2024", stringResource(Res.string.gallery_fact_runtime), stringResource(Res.string.gallery_fact_genre)),
            badges = listOf("4K", "HDR"),
            modifier = inset,
        )
        Row(inset, horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
            DodoBadge(text = stringResource(Res.string.gallery_card_badge), tone = DodoBadgeTone.Accent)
            DodoBadge(text = "8.4", icon = Lucide.Star)
        }
        FlowRow(
            modifier = inset,
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        ) {
            DodoChip(text = stringResource(Res.string.gallery_chip_selected), selected = selectedChip == 0, onClick = { selectedChip = 0 })
            DodoChip(
                text = stringResource(Res.string.gallery_chip_unselected),
                selected = selectedChip == 1,
                onClick = { selectedChip = 1 },
            )
            DodoChip(text = stringResource(Res.string.gallery_chip_disabled), onClick = {}, enabled = false)
        }
        DodoChipRow(
            options = (1..CHIP_ROW_SIZE).map { stringResource(Res.string.gallery_chip_season, it.toString()) },
            selectedIndex = rowChip,
            onSelectedIndexChange = { rowChip = it },
            contentPadding = contentPadding,
            modifier = Modifier.testTag("gallery-chip-row"),
        )
        DodoSegmentedControl(
            options =
                listOf(
                    stringResource(Res.string.gallery_segment_first),
                    stringResource(Res.string.gallery_segment_second),
                    stringResource(Res.string.gallery_segment_third),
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
            title = stringResource(Res.string.gallery_switch_title),
            description = stringResource(Res.string.gallery_switch_description),
            checked = on,
            onCheckedChange = { on = it },
            modifier = Modifier.testTag("gallery-switch"),
        )
        DodoValueRow(
            title = stringResource(Res.string.gallery_value_title),
            value = stringResource(Res.string.gallery_option_a),
            onClick = {},
        )
        DodoSwitchRow(title = stringResource(Res.string.gallery_switch_disabled), checked = false, onCheckedChange = {}, enabled = false)
        DodoSliderRow(
            title = stringResource(Res.string.gallery_slider_title),
            value = value,
            onValueChange = { value = it },
            valueRange = 0f..4f,
            steps = 3,
            valueLabel = stringResource(Res.string.gallery_slider_value, value.toInt().toString()),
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
        DodoTextField(state = plain, placeholder = stringResource(Res.string.gallery_field_plain))
        DodoSearchField(
            state = search,
            placeholder = stringResource(Res.string.gallery_field_search),
            onSearch = {},
            modifier = Modifier.testTag("gallery-search"),
        )
        DodoTextField(
            state = error,
            placeholder = stringResource(Res.string.gallery_field_error),
            supportingText = stringResource(Res.string.gallery_field_error_hint),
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
            title = stringResource(Res.string.gallery_list_row),
            description = stringResource(Res.string.gallery_list_supporting),
            selected = selected == 0,
            onClick = { selected = 0 },
            leading = { DodoIcon(imageVector = Lucide.Settings, contentDescription = null, tint = DodoTheme.colors.primary) },
        )
        DodoListItem(title = stringResource(Res.string.gallery_list_selected), selected = selected == 1, onClick = { selected = 1 })
        DodoListItem(title = stringResource(Res.string.gallery_list_disabled), onClick = {}, enabled = false)
        DodoListItem(
            title = stringResource(Res.string.gallery_list_overflow),
            onClick = {},
            action = {
                DodoOverflowMenu(
                    contentDescription = stringResource(Res.string.common_more_options),
                    items =
                        listOf(
                            DodoMenuItem(label = stringResource(Res.string.gallery_menu_first), onClick = {}),
                            DodoMenuItem(label = stringResource(Res.string.gallery_menu_destructive), onClick = {}, destructive = true),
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
                text = stringResource(Res.string.gallery_feedback_linear),
                style = DodoTheme.typography.label,
                color = DodoTheme.colors.onSurfaceVariant,
            )
            DodoLinearProgress(progress = 0.4f, modifier = Modifier.fillMaxWidth())
            DodoText(
                text = stringResource(Res.string.gallery_feedback_indeterminate),
                style = DodoTheme.typography.label,
                color = DodoTheme.colors.onSurfaceVariant,
            )
            DodoLinearProgressIndeterminate(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l), verticalAlignment = Alignment.CenterVertically) {
                DodoCircularProgress(contentDescription = loading)
                LoadingIndicator(contentDescription = loading)
                DodoText(
                    text = stringResource(Res.string.gallery_feedback_loading),
                    style = DodoTheme.typography.body,
                    color = DodoTheme.colors.onSurfaceVariant,
                )
            }
            DodoText(
                text = stringResource(Res.string.gallery_feedback_skeleton),
                style = DodoTheme.typography.label,
                color = DodoTheme.colors.onSurfaceVariant,
            )
        }
        ProvideSkeletonPulse { DodoMediaRailSkeleton(contentPadding = margin) }
    }
}
