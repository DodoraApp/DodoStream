package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle

/** Maps the native Dodo color tokens one-to-one into the Material 3 Expressive color scheme. */
internal fun dodoColorScheme(colors: DodoColors): ColorScheme =
    darkColorScheme(
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryContainer = colors.primaryContainer,
        onPrimaryContainer = colors.onPrimaryContainer,
        inversePrimary = lerp(colors.primary, colors.surface, 0.45f),
        secondary = colors.secondary,
        onSecondary = colors.onSecondary,
        secondaryContainer = colors.secondaryContainer,
        onSecondaryContainer = colors.onSecondaryContainer,
        tertiary = colors.tertiary,
        onTertiary = colors.onTertiary,
        tertiaryContainer = colors.tertiaryContainer,
        onTertiaryContainer = colors.onTertiaryContainer,
        background = colors.background,
        onBackground = colors.onBackground,
        surface = colors.surface,
        onSurface = colors.onSurface,
        surfaceVariant = colors.surfaceVariant,
        onSurfaceVariant = colors.onSurfaceVariant,
        surfaceTint = colors.primary,
        inverseSurface = colors.onSurface,
        inverseOnSurface = colors.surface,
        error = colors.error,
        onError = colors.onError,
        errorContainer = colors.errorContainer,
        onErrorContainer = colors.onErrorContainer,
        outline = colors.outline,
        outlineVariant = colors.outlineVariant,
        scrim = colors.scrim,
        surfaceBright = colors.surfaceContainerHighest,
        surfaceContainer = colors.surfaceContainer,
        surfaceContainerHigh = colors.surfaceContainerHigh,
        surfaceContainerHighest = colors.surfaceContainerHighest,
        surfaceContainerLow = colors.surfaceContainerLow,
        surfaceContainerLowest = colors.surfaceContainerLowest,
        surfaceDim = colors.background,
    )

/** Material 3 shape roles use the native Dodo radius scale. */
internal fun dodoMaterialShapes(): Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(DodoDimens.borderRadii.s),
        small = RoundedCornerShape(DodoDimens.borderRadii.m),
        medium = RoundedCornerShape(DodoDimens.borderRadii.l),
        large = RoundedCornerShape(DodoDimens.borderRadii.xl),
        extraLarge = RoundedCornerShape(DodoDimens.borderRadii.xxl),
    )

/** Material 3 text roles mapped to [typography]; colors stay unspecified so Material 3 content colors apply. */
internal fun dodoMaterialTypography(typography: DodoTypography): Typography {
    val display = typography.display.withoutColor()
    val headline = typography.headline.withoutColor()
    val title = typography.title.withoutColor()
    val subtitle = typography.subtitle.withoutColor()
    val body = typography.body.withoutColor()
    val bodySmall = typography.bodySmall.withoutColor()
    val label = typography.label.withoutColor()
    val button = typography.button.withoutColor()
    return Typography(
        displayLarge = display,
        displayMedium = display,
        displaySmall = headline,
        headlineLarge = headline,
        headlineMedium = headline,
        headlineSmall = title,
        titleLarge = title,
        titleMedium = subtitle,
        titleSmall = subtitle,
        bodyLarge = body,
        bodyMedium = body,
        bodySmall = bodySmall,
        labelLarge = button,
        labelMedium = label,
        labelSmall = label,
    )
}

private fun TextStyle.withoutColor(): TextStyle = copy(color = Color.Unspecified)

/** Provides Material 3 Expressive configured from the native Dodo tokens; components keep stock behavior. */
@Composable
internal fun DodoMaterialTheme(
    colors: DodoColors,
    typography: DodoTypography,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(colors) { dodoColorScheme(colors) }
    val shapes = remember { dodoMaterialShapes() }
    val materialTypography = remember(typography) { dodoMaterialTypography(typography) }
    val motionScheme = remember { MotionScheme.expressive() }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motionScheme,
        shapes = shapes,
        typography = materialTypography,
    ) {
        // Without a root Surface the content colour would stay black, and with it every ripple and focus state layer.
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
    }
}
