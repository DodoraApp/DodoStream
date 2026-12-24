package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.designsystem.component.DodoChoiceRow
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoSubtitlePreview
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_advanced
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_background
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_background_color
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_background_off
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_color_black
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_color_blue
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_color_cream
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_color_cyan
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_color_gray
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_color_white
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_color_yellow
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_font
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_font_serif
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_font_standard
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_font_typewriter
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_percent
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_position
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_position_high
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_position_low
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_position_normal
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_preset
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_preset_box
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_preset_cinema
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_preset_classic
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_preset_yellow
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_sample_first
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_sample_second
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_size
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_size_huge
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_size_large
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_size_medium
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_size_small
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_text_color
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_text_opacity
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.settings.SubtitleBackgroundColor
import app.dodora.dodostream.core.model.settings.SubtitleFont
import app.dodora.dodostream.core.model.settings.SubtitlePosition
import app.dodora.dodostream.core.model.settings.SubtitlePreset
import app.dodora.dodostream.core.model.settings.SubtitleSize
import app.dodora.dodostream.core.model.settings.SubtitleStyle
import app.dodora.dodostream.core.model.settings.SubtitleTextColor
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** How subtitles look. The preview stays in sight, beside the choices on a wide window and above them on others. */
@Composable
internal fun SubtitlesPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<SettingsStore>()
    val scope = rememberCoroutineScope()
    val stored by store.subtitleStyle.collectAsStateWithLifecycle(null)
    val style = stored ?: return
    val change: ((SubtitleStyle) -> SubtitleStyle) -> Unit = { scope.launch { store.changeSubtitleStyle(it) } }
    val spacing = DodoDimens.spacing
    SettingsPage(stringResource(Res.string.settings_subtitles_title), onBack, modifier.testTag("settings-subtitles-page")) {
        if (DodoTheme.windowSizeClass.usesSidePanel) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
                Choices(style, change, Modifier.weight(1f))
                Preview(style, Modifier.weight(1f).padding(vertical = spacing.m))
            }
        } else {
            Preview(style, Modifier.fillMaxWidth().padding(top = spacing.m))
            Choices(style, change, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Preview(
    style: SubtitleStyle,
    modifier: Modifier = Modifier,
) {
    DodoSubtitlePreview(
        lines =
            listOf(
                stringResource(Res.string.settings_subtitles_sample_first),
                stringResource(Res.string.settings_subtitles_sample_second),
            ),
        style = style.look,
        modifier = modifier.testTag("subtitles-preview"),
    )
}

@Composable
private fun Choices(
    style: SubtitleStyle,
    onChange: ((SubtitleStyle) -> SubtitleStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showsAdvanced by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.s),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        Choice(
            id = "preset",
            title = Res.string.settings_subtitles_preset,
            options = SubtitlePreset.entries,
            // An adjusted preset is no longer that preset, and a press on it brings it back.
            selected = style.preset.takeUnless { style.isAdjusted },
            label = { stringResource(it.label) },
            onSelect = { preset -> onChange { it.with(preset) } },
            isFirst = true,
        )
        Choice(
            id = "size",
            title = Res.string.settings_subtitles_size,
            options = SubtitleSize.entries,
            selected = style.size,
            label = { stringResource(it.label) },
            onSelect = { size -> onChange { it.copy(size = size) } },
        )
        DodoListItem(
            title = stringResource(Res.string.settings_subtitles_advanced),
            onClick = { showsAdvanced = !showsAdvanced },
            trailing = { DodoIcon(if (showsAdvanced) Lucide.ChevronUp else Lucide.ChevronDown, contentDescription = null) },
            modifier =
                Modifier
                    .semantics {
                        if (showsAdvanced) {
                            collapse { true.also { showsAdvanced = false } }
                        } else {
                            expand { true.also { showsAdvanced = true } }
                        }
                    }.screenFocus("advanced")
                    .testTag("subtitles-advanced"),
        )
        if (showsAdvanced) Advanced(style, onChange)
    }
}

@Composable
private fun Advanced(
    style: SubtitleStyle,
    onChange: ((SubtitleStyle) -> SubtitleStyle) -> Unit,
) {
    Choice(
        id = "position",
        title = Res.string.settings_subtitles_position,
        options = SubtitlePosition.entries,
        selected = style.position,
        label = { stringResource(it.label) },
        onSelect = { position -> onChange { it.copy(position = position) } },
    )
    Choice(
        id = "font",
        title = Res.string.settings_subtitles_font,
        options = SubtitleFont.entries,
        selected = style.font,
        label = { stringResource(it.label) },
        onSelect = { font -> onChange { it.copy(font = font) } },
    )
    Choice(
        id = "text-color",
        title = Res.string.settings_subtitles_text_color,
        options = SubtitleTextColor.entries,
        selected = style.textColor,
        label = { stringResource(it.label) },
        onSelect = { color -> onChange { it.copy(textColor = color) } },
    )
    Choice(
        id = "text-opacity",
        title = Res.string.settings_subtitles_text_opacity,
        options = TextOpacities,
        selected = style.textOpacity,
        label = { stringResource(Res.string.settings_subtitles_percent, it) },
        onSelect = { opacity -> onChange { it.copy(textOpacity = opacity) } },
    )
    Choice(
        id = "background",
        title = Res.string.settings_subtitles_background,
        options = BackgroundOpacities,
        selected = style.backgroundOpacity,
        label = {
            if (it == 0) {
                stringResource(Res.string.settings_subtitles_background_off)
            } else {
                stringResource(Res.string.settings_subtitles_percent, it)
            }
        },
        onSelect = { opacity -> onChange { it.copy(backgroundOpacity = opacity) } },
    )
    if (style.backgroundOpacity == 0) return
    Choice(
        id = "background-color",
        title = Res.string.settings_subtitles_background_color,
        options = SubtitleBackgroundColor.entries,
        selected = style.backgroundColor,
        label = { stringResource(it.label) },
        onSelect = { color -> onChange { it.copy(backgroundColor = color) } },
    )
}

@Composable
private fun <T> Choice(
    id: String,
    title: StringResource,
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    isFirst: Boolean = false,
) {
    DodoChoiceRow(
        title = stringResource(title),
        options = options.map { label(it) },
        selectedIndex = options.indexOf(selected),
        onSelectedIndexChange = { onSelect(options[it]) },
        focusId = "subtitles-$id",
        initialFocus = isFirst,
    )
}

private val TextOpacities = listOf(100, 80, 60)
private val BackgroundOpacities = listOf(0, 25, 50, 75, 100)

private val SubtitlePreset.label: StringResource
    get() =
        when (this) {
            SubtitlePreset.Classic -> Res.string.settings_subtitles_preset_classic
            SubtitlePreset.Box -> Res.string.settings_subtitles_preset_box
            SubtitlePreset.Yellow -> Res.string.settings_subtitles_preset_yellow
            SubtitlePreset.Cinema -> Res.string.settings_subtitles_preset_cinema
        }

private val SubtitleSize.label: StringResource
    get() =
        when (this) {
            SubtitleSize.Small -> Res.string.settings_subtitles_size_small
            SubtitleSize.Medium -> Res.string.settings_subtitles_size_medium
            SubtitleSize.Large -> Res.string.settings_subtitles_size_large
            SubtitleSize.Huge -> Res.string.settings_subtitles_size_huge
        }

private val SubtitlePosition.label: StringResource
    get() =
        when (this) {
            SubtitlePosition.Low -> Res.string.settings_subtitles_position_low
            SubtitlePosition.Normal -> Res.string.settings_subtitles_position_normal
            SubtitlePosition.High -> Res.string.settings_subtitles_position_high
        }

private val SubtitleFont.label: StringResource
    get() =
        when (this) {
            SubtitleFont.Standard -> Res.string.settings_subtitles_font_standard
            SubtitleFont.Serif -> Res.string.settings_subtitles_font_serif
            SubtitleFont.Typewriter -> Res.string.settings_subtitles_font_typewriter
        }

private val SubtitleTextColor.label: StringResource
    get() =
        when (this) {
            SubtitleTextColor.White -> Res.string.settings_subtitles_color_white
            SubtitleTextColor.Cream -> Res.string.settings_subtitles_color_cream
            SubtitleTextColor.Yellow -> Res.string.settings_subtitles_color_yellow
            SubtitleTextColor.Cyan -> Res.string.settings_subtitles_color_cyan
        }

private val SubtitleBackgroundColor.label: StringResource
    get() =
        when (this) {
            SubtitleBackgroundColor.Black -> Res.string.settings_subtitles_color_black
            SubtitleBackgroundColor.Gray -> Res.string.settings_subtitles_color_gray
            SubtitleBackgroundColor.Blue -> Res.string.settings_subtitles_color_blue
        }
