package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.gallery_chrome_rail
import app.dodora.dodostream.core.designsystem.resources.gallery_chrome_tab_bar
import app.dodora.dodostream.core.designsystem.resources.gallery_open_pushed
import app.dodora.dodostream.core.designsystem.resources.gallery_section_backdrop
import app.dodora.dodostream.core.designsystem.resources.gallery_section_buttons
import app.dodora.dodostream.core.designsystem.resources.gallery_section_cards
import app.dodora.dodostream.core.designsystem.resources.gallery_section_chrome
import app.dodora.dodostream.core.designsystem.resources.gallery_section_colors
import app.dodora.dodostream.core.designsystem.resources.gallery_section_feedback
import app.dodora.dodostream.core.designsystem.resources.gallery_section_fields
import app.dodora.dodostream.core.designsystem.resources.gallery_section_lists
import app.dodora.dodostream.core.designsystem.resources.gallery_section_media_rows
import app.dodora.dodostream.core.designsystem.resources.gallery_section_overlays
import app.dodora.dodostream.core.designsystem.resources.gallery_section_selection
import app.dodora.dodostream.core.designsystem.resources.gallery_section_settings
import app.dodora.dodostream.core.designsystem.resources.gallery_section_spacing
import app.dodora.dodostream.core.designsystem.resources.gallery_section_states
import app.dodora.dodostream.core.designsystem.resources.gallery_section_theme
import app.dodora.dodostream.core.designsystem.resources.gallery_section_transitions
import app.dodora.dodostream.core.designsystem.resources.gallery_section_typography
import app.dodora.dodostream.core.designsystem.resources.gallery_title
import app.dodora.dodostream.core.designsystem.resources.gallery_window_info
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.message.AppMessages
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The UI kit review screen (dev builds only): one scrolling page that renders the design foundation and every
 * high-level component, both navigation chrome variants and the overlays, with a live preset picker. It carries no
 * product content; it adapts to the window like the rest of the app, so it is reviewed at TV, tablet and phone sizes.
 */
@Composable
internal fun DevGalleryScreen(
    presetId: String,
    onPresetChange: (String) -> Unit,
    contentPadding: PaddingValues,
    onOpenPushedScreen: () -> Unit,
    onOpenPanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messages = koinInject<AppMessages>()
    val windowSizeClass = DodoTheme.windowSizeClass
    val chrome = stringResource(if (windowSizeClass.usesNavRail) Res.string.gallery_chrome_rail else Res.string.gallery_chrome_tab_bar)
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().focusRestorer().testTag("gallery-list"),
            contentPadding =
                PaddingValues(
                    top = contentPadding.calculateTopPadding() + DodoDimens.spacing.l,
                    bottom = contentPadding.calculateBottomPadding() + DodoDimens.spacing.xl,
                ),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xl),
        ) {
            item(key = "header", contentType = "header") {
                Column(
                    Modifier.padding(contentPadding.horizontal()),
                    verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
                ) {
                    DodoText(text = stringResource(Res.string.gallery_title), style = DodoTheme.typography.headline, maxLines = 1)
                    DodoText(
                        text =
                            stringResource(
                                Res.string.gallery_window_info,
                                windowSizeClass.width.name,
                                windowSizeClass.height.name,
                                chrome,
                            ),
                        style = DodoTheme.typography.bodySmall,
                        color = DodoTheme.colors.onSurfaceVariant,
                    )
                }
            }
            section(contentPadding, key = "theme", title = { stringResource(Res.string.gallery_section_theme) }) {
                PresetPicker(presetId = presetId, onPresetChange = onPresetChange)
            }
            section(contentPadding, key = "colors", title = { stringResource(Res.string.gallery_section_colors) }) { ColorSwatches() }
            section(
                contentPadding,
                key = "typography",
                title = { stringResource(Res.string.gallery_section_typography) },
            ) { TypographySamples() }
            section(contentPadding, key = "spacing", title = { stringResource(Res.string.gallery_section_spacing) }) { SpacingAndRadii() }
            section(contentPadding, key = "buttons", title = { stringResource(Res.string.gallery_section_buttons) }) { ButtonSamples() }
            section(contentPadding, key = "selection", title = {
                stringResource(Res.string.gallery_section_selection)
            }, bleed = true) { SelectionSamples(contentPadding.horizontal()) }
            section(
                contentPadding,
                key = "settings",
                title = { stringResource(Res.string.gallery_section_settings) },
            ) { SettingRowSamples() }
            section(contentPadding, key = "fields", title = { stringResource(Res.string.gallery_section_fields) }) { FieldSamples() }
            section(
                contentPadding,
                key = "media-rows",
                title = { stringResource(Res.string.gallery_section_media_rows) },
            ) { MediaRowSamples() }
            section(contentPadding, key = "lists", title = { stringResource(Res.string.gallery_section_lists) }) { ListSamples() }
            section(contentPadding, key = "cards", title = {
                stringResource(Res.string.gallery_section_cards)
            }, bleed = true) { CardSamples(contentPadding.horizontal(), onMessage = messages::show) }
            section(contentPadding, key = "feedback", title = {
                stringResource(Res.string.gallery_section_feedback)
            }, bleed = true) { FeedbackSamples(contentPadding.horizontal()) }
            section(contentPadding, key = "states", title = { stringResource(Res.string.gallery_section_states) }) { StateSamples() }
            section(contentPadding, key = "overlays", title = { stringResource(Res.string.gallery_section_overlays) }) {
                OverlaySamples(onMessage = messages::show, onOpenPanel = onOpenPanel)
            }
            section(contentPadding, key = "chrome", title = { stringResource(Res.string.gallery_section_chrome) }) { ChromePreviews() }
            section(contentPadding, key = "backdrop", title = { stringResource(Res.string.gallery_section_backdrop) }) { BackdropSamples() }
            section(contentPadding, key = "transitions", title = { stringResource(Res.string.gallery_section_transitions) }) {
                DodoButton(
                    text = stringResource(Res.string.gallery_open_pushed),
                    onClick = onOpenPushedScreen,
                    modifier = Modifier.testTag("gallery-open-pushed").screenFocus("push"),
                )
            }
        }
    }
}

/**
 * A titled section. Content is inset by the page margins like the title; a [bleed] section (card rails) runs to the screen
 * edge and insets its own content padding instead, so focus rings and scaled cards are never clipped by the list.
 */
private fun LazyListScope.section(
    contentPadding: PaddingValues,
    key: String,
    title: @Composable () -> String,
    bleed: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    item(key = key, contentType = "section") {
        Column(
            modifier = Modifier.fillMaxWidth().testTag("gallery-section-$key"),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
        ) {
            DodoText(
                text = title(),
                style = DodoTheme.typography.title,
                maxLines = 1,
                modifier = Modifier.padding(contentPadding.horizontal()),
            )
            Column(
                modifier = if (bleed) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().padding(contentPadding.horizontal()),
                content = content,
            )
        }
    }
}

/** Only the page margins, for content that already sits below the top inset. */
@Composable
private fun PaddingValues.horizontal(): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(start = calculateStartPadding(layoutDirection), end = calculateEndPadding(layoutDirection))
}
