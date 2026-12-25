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
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.message.AppMessages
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
    val chrome = if (windowSizeClass.usesNavRail) "NavRail" else "TabBar"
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
                    DodoText(text = "UI kit gallery", style = DodoTheme.typography.headline, maxLines = 1)
                    DodoText(
                        text =
                            "Window ${windowSizeClass.width.name} × ${windowSizeClass.height.name} · $chrome",
                        style = DodoTheme.typography.bodySmall,
                        color = DodoTheme.colors.onSurfaceVariant,
                    )
                }
            }
            section(contentPadding, key = "theme", title = { "Theme preset" }) {
                PresetPicker(presetId = presetId, onPresetChange = onPresetChange)
            }
            section(contentPadding, key = "colors", title = { "Colors" }) { ColorSwatches() }
            section(
                contentPadding,
                key = "typography",
                title = { "Typography" },
            ) { TypographySamples() }
            section(contentPadding, key = "spacing", title = { "Spacing and radii" }) { SpacingAndRadii() }
            section(contentPadding, key = "buttons", title = { "Buttons" }) { ButtonSamples() }
            section(contentPadding, key = "selection", title = {
                "Chips and segments"
            }, bleed = true) { SelectionSamples(contentPadding.horizontal()) }
            section(
                contentPadding,
                key = "settings",
                title = { "Setting rows" },
            ) { SettingRowSamples() }
            section(contentPadding, key = "fields", title = { "Text fields" }) { FieldSamples() }
            section(
                contentPadding,
                key = "media-rows",
                title = { "Media rows" },
            ) { MediaRowSamples() }
            section(contentPadding, key = "lists", title = { "List rows" }) { ListSamples() }
            section(contentPadding, key = "cards", title = {
                "Cards"
            }, bleed = true) { CardSamples(contentPadding.horizontal(), onMessage = messages::show) }
            section(contentPadding, key = "feedback", title = {
                "Progress and loading"
            }, bleed = true) { FeedbackSamples(contentPadding.horizontal()) }
            section(contentPadding, key = "states", title = { "Empty and error states" }) { StateSamples() }
            section(contentPadding, key = "overlays", title = { "Overlays" }) {
                OverlaySamples(onMessage = messages::show, onOpenPanel = onOpenPanel)
            }
            section(contentPadding, key = "chrome", title = { "Navigation chrome" }) { ChromePreviews() }
            section(contentPadding, key = "backdrop", title = { "Backdrop and scrims" }) { BackdropSamples() }
            section(contentPadding, key = "transitions", title = { "Screen transitions" }) {
                DodoButton(
                    text = "Push a screen",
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
