package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoChip
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.gallery_type_sample
import app.dodora.dodostream.core.designsystem.resources.preset_amethyst
import app.dodora.dodostream.core.designsystem.resources.preset_ember
import app.dodora.dodostream.core.designsystem.resources.preset_emerald
import app.dodora.dodostream.core.designsystem.resources.preset_sapphire
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoThemePresets
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import org.jetbrains.compose.resources.stringResource

/** Chips for every registered preset; picking one re-themes the whole app, chrome included. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetPicker(
    presetId: String,
    onPresetChange: (String) -> Unit,
) {
    val labels =
        mapOf(
            "emerald" to stringResource(Res.string.preset_emerald),
            "sapphire" to stringResource(Res.string.preset_sapphire),
            "amethyst" to stringResource(Res.string.preset_amethyst),
            "ember" to stringResource(Res.string.preset_ember),
        )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
    ) {
        DodoThemePresets.all.forEach { preset ->
            DodoChip(
                text = labels[preset.id] ?: preset.id,
                selected = preset.id == presetId,
                onClick = { onPresetChange(preset.id) },
                modifier =
                    Modifier
                        .screenFocus("preset-${preset.id}", initial = preset.id == presetId)
                        .testTag("gallery-preset-${preset.id}"),
            )
        }
    }
}

/** Lets a long token name wrap between its words instead of ending in an ellipsis. */
private fun String.wrappable() = replace("Container", "\u200BContainer\u200B")

/**
 * The active preset's color roles as swatches in an aligned grid (two columns on compact windows, four otherwise).
 * The labels are the token names, which are code identifiers.
 */
@Composable
internal fun ColorSwatches() {
    val colors = DodoTheme.colors
    val columns = if (DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Compact) COMPACT_COLUMNS else WIDE_COLUMNS
    val tokens = tokens(colors)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        tokens.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
                row.forEach { (name, color) ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(DodoDimens.iconSizes.xLarge)
                                .background(color, RoundedCornerShape(DodoDimens.borderRadii.s)),
                        )
                        DodoText(text = name.wrappable(), style = DodoTheme.typography.label, color = colors.onSurfaceVariant)
                    }
                }
                // Empty cells keep the swatches of an incomplete last row as wide as the rows above.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private const val COMPACT_COLUMNS = 2
private const val WIDE_COLUMNS = 4

private fun tokens(colors: DodoColors): List<Pair<String, Color>> =
    listOf(
        "background" to colors.background,
        "surfaceContainerLow" to colors.surfaceContainerLow,
        "surfaceContainer" to colors.surfaceContainer,
        "surfaceContainerHigh" to colors.surfaceContainerHigh,
        "surfaceContainerHighest" to colors.surfaceContainerHighest,
        "onSurface" to colors.onSurface,
        "primary" to colors.primary,
        "primaryContainer" to colors.primaryContainer,
        "secondary" to colors.secondary,
        "secondaryContainer" to colors.secondaryContainer,
        "tertiary" to colors.tertiary,
        "tertiaryContainer" to colors.tertiaryContainer,
        "error" to colors.error,
        "outline" to colors.outline,
        "outlineVariant" to colors.outlineVariant,
        "onSurfaceVariant" to colors.onSurfaceVariant,
        "disabled" to colors.disabled,
        "scrim" to colors.scrim,
    )

/** Every text role in the native scale. The labels are role names, which are code identifiers. */
@Composable
internal fun TypographySamples() {
    val typography = DodoTheme.typography
    val sample = stringResource(Res.string.gallery_type_sample)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        listOf(
            "display" to typography.display,
            "headline" to typography.headline,
            "title" to typography.title,
            "subtitle" to typography.subtitle,
            "body" to typography.body,
            "bodySmall" to typography.bodySmall,
            "label" to typography.label,
            "button" to typography.button,
        ).forEach { (name, style) ->
            Column {
                DodoText(
                    text = "$name · ${style.fontSize.value.toInt()}/${style.lineHeight.value.toInt()}",
                    style = typography.label,
                    color = DodoTheme.colors.onSurfaceVariant,
                )
                DodoText(text = sample, style = style, maxLines = 2)
            }
        }
    }
}

/** The spacing and radius scales as boxes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpacingAndRadii() {
    val colors = DodoTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
        ) {
            listOf(
                "xs" to DodoDimens.spacing.xs,
                "s" to DodoDimens.spacing.s,
                "m" to DodoDimens.spacing.m,
                "l" to DodoDimens.spacing.l,
                "xl" to DodoDimens.spacing.xl,
                "xxl" to DodoDimens.spacing.xxl,
            ).forEach { (name, size) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
                    Box(Modifier.width(size).size(DodoDimens.spacing.s).background(colors.primary))
                    DodoText(text = "$name ${size.value.toInt()}", style = DodoTheme.typography.label, color = colors.onSurfaceVariant)
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
        ) {
            listOf(
                "s" to DodoDimens.borderRadii.s,
                "m" to DodoDimens.borderRadii.m,
                "l" to DodoDimens.borderRadii.l,
                "xl" to DodoDimens.borderRadii.xl,
                "xxl" to DodoDimens.borderRadii.xxl,
            ).forEach { (name, radius) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
                ) {
                    Box(Modifier.size(DodoDimens.iconSizes.xLarge).background(colors.surfaceContainerHigh, RoundedCornerShape(radius)))
                    DodoText(text = "$name ${radius.value.toInt()}", style = DodoTheme.typography.label, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
