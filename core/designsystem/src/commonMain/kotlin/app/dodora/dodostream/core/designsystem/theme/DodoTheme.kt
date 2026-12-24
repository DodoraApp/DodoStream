package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalDodoColors = staticCompositionLocalOf { DodoColors.Emerald }
internal val LocalDodoTypography = staticCompositionLocalOf<DodoTypography> { error("DodoTypography is provided by DodoTheme") }
internal val LocalDodoWindowSizeClass = staticCompositionLocalOf { DodoWindowSizeClass.default() }

/**
 * Provides the native DodoStream colors of [presetId], typography, adaptive window class, and the Material 3
 * Expressive theme. Stock Material 3 components keep their native ripple and focus state layers; custom Dodo
 * foundation components pass [app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication] explicitly.
 *
 * [windowSizeClass] is an explicit override for tests and previews; production UI reads the current adaptive
 * window information from Compose.
 */
@Composable
fun DodoTheme(
    presetId: String = DodoThemePresets.DEFAULT_ID,
    windowSizeClass: DodoWindowSizeClass? = null,
    content: @Composable () -> Unit,
) {
    val colors = DodoThemePresets.byId(presetId).colors
    val typography = rememberDodoTypography(colors)
    val adaptiveSizeClass = windowSizeClass ?: rememberDodoWindowSizeClass()
    CompositionLocalProvider(
        LocalDodoColors provides colors,
        LocalDodoTypography provides typography,
        LocalDodoWindowSizeClass provides adaptiveSizeClass,
    ) {
        DodoMaterialTheme(colors = colors, typography = typography, content = content)
    }
}

/** Current theme values inside [DodoTheme]. */
object DodoTheme {
    val colors: DodoColors
        @Composable @ReadOnlyComposable
        get() = LocalDodoColors.current

    val typography: DodoTypography
        @Composable @ReadOnlyComposable
        get() = LocalDodoTypography.current

    val windowSizeClass: DodoWindowSizeClass
        @Composable @ReadOnlyComposable
        get() = LocalDodoWindowSizeClass.current
}
