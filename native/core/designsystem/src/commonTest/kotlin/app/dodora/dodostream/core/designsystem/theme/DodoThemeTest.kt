package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoThemeTest {
    @Test
    fun `the default preset is emerald and all native presets are registered`() {
        assertEquals("emerald", DodoThemePresets.DEFAULT_ID)
        assertEquals(listOf("emerald", "sapphire", "amethyst", "ember"), DodoThemePresets.all.map { it.id })
        assertEquals(DodoColors.Emerald, DodoThemePresets.byId(DodoThemePresets.DEFAULT_ID).colors)
        assertEquals(DodoColors.Emerald, DodoThemePresets.byId("unknown-preset").colors)
        assertTrue(DodoThemePresets.all.none { it.id == "default" })
    }

    @Test
    fun `DodoTheme exposes the selected preset colors, typography and window class`() =
        runComposeUiTest {
            val presetId = mutableStateOf(DodoThemePresets.DEFAULT_ID)
            var colors: DodoColors? = null
            var typography: DodoTypography? = null
            var windowSizeClass: DodoWindowSizeClass? = null
            setContent {
                DodoTheme(
                    presetId = presetId.value,
                    windowSizeClass = DodoWindowSizeClass.fromDp(width = 400.dp, height = 800.dp),
                ) {
                    colors = DodoTheme.colors
                    typography = DodoTheme.typography
                    windowSizeClass = DodoTheme.windowSizeClass
                }
            }
            waitForIdle()
            assertEquals(DodoColors.Emerald, colors)
            assertEquals(48f, typography?.display?.fontSize?.value)
            assertEquals(16f, typography?.body?.fontSize?.value)
            assertEquals(14f, typography?.bodySmall?.fontSize?.value)
            assertEquals(14f, typography?.label?.fontSize?.value)
            assertEquals(DodoWindowSizeClass(DodoWidthSizeClass.Compact, DodoHeightSizeClass.Medium), windowSizeClass)

            presetId.value = "sapphire"
            waitForIdle()
            assertEquals(DodoColors.Sapphire, colors)
        }

    @Test
    fun `all presets keep key foreground and background pairs readable`() {
        DodoThemePresets.all.forEach { preset ->
            val colors = preset.colors
            assertContrast(preset.id, "onBackground/background", colors.onBackground, colors.background)
            assertContrast(preset.id, "onSurfaceVariant/background", colors.onSurfaceVariant, colors.background)
            assertContrast(preset.id, "onPrimary/primary", colors.onPrimary, colors.primary)
            assertContrast(preset.id, "onPrimaryContainer/primaryContainer", colors.onPrimaryContainer, colors.primaryContainer)
            assertContrast(preset.id, "onSecondaryContainer/secondaryContainer", colors.onSecondaryContainer, colors.secondaryContainer)
            assertContrast(preset.id, "onErrorContainer/errorContainer", colors.onErrorContainer, colors.errorContainer)
            assertContrast(preset.id, "error/background", colors.error, colors.background)
        }
    }

    @Test
    fun `body copy roles never drop below the 14sp TV floor`() {
        runComposeUiTest {
            var typography: DodoTypography? = null
            setContent { DodoTheme { typography = DodoTheme.typography } }
            waitForIdle()
            val tokens = typography!!
            listOf(
                "subtitle" to tokens.subtitle,
                "body" to tokens.body,
                "bodySmall" to tokens.bodySmall,
                "label" to tokens.label,
                "button" to tokens.button,
            ).forEach { (name, style) ->
                assertTrue(style.fontSize.value >= 14f, "$name must be at least 14sp, was ${style.fontSize.value}")
            }
        }
    }

    private fun assertContrast(
        preset: String,
        pair: String,
        foreground: Color,
        background: Color,
    ) {
        val lighter = maxOf(foreground.luminance(), background.luminance())
        val darker = minOf(foreground.luminance(), background.luminance())
        val ratio = (lighter + 0.05f) / (darker + 0.05f)
        assertTrue(ratio >= 4.5f, "$preset $pair contrast was $ratio")
    }
}
