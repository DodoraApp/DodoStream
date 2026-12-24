package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class DodoMaterialThemeTest {
    @Test
    fun `material color roles map one-to-one from the native Dodo colors`() =
        runComposeUiTest {
            var scheme: ColorScheme? = null
            setContent {
                DodoTheme {
                    scheme = MaterialTheme.colorScheme
                }
            }
            waitForIdle()
            val colors = DodoColors.Emerald
            assertEquals(colors.primary, scheme?.primary)
            assertEquals(colors.onPrimary, scheme?.onPrimary)
            assertEquals(colors.primaryContainer, scheme?.primaryContainer)
            assertEquals(colors.background, scheme?.background)
            assertEquals(colors.surfaceContainer, scheme?.surfaceContainer)
            assertEquals(colors.onSurface, scheme?.onSurface)
            assertEquals(colors.onSurfaceVariant, scheme?.onSurfaceVariant)
            assertEquals(colors.error, scheme?.error)
            assertEquals(colors.outline, scheme?.outline)
        }

    @Test
    fun `material shapes use the native Dodo radius scale`() =
        runComposeUiTest {
            var largeRadius = 0f
            var extraLargeRadius = 0f
            setContent {
                DodoTheme {
                    val large = MaterialTheme.shapes.large as RoundedCornerShape
                    val extraLarge = MaterialTheme.shapes.extraLarge as RoundedCornerShape
                    largeRadius = large.topStart.toPx(Size(100f, 100f), Density(1f))
                    extraLargeRadius = extraLarge.topStart.toPx(Size(100f, 100f), Density(1f))
                }
            }
            waitForIdle()
            assertEquals(DodoDimens.borderRadii.xl.value, largeRadius)
            assertEquals(DodoDimens.borderRadii.xxl.value, extraLargeRadius)
        }

    @Test
    fun `material typography maps the native Dodo styles with unspecified colors`() =
        runComposeUiTest {
            var material: Typography? = null
            var dodo: DodoTypography? = null
            setContent {
                DodoTheme {
                    material = MaterialTheme.typography
                    dodo = DodoTheme.typography
                }
            }
            waitForIdle()
            val typography = material!!
            val tokens = dodo!!
            assertEquals(tokens.headline.fontFamily, typography.headlineLarge.fontFamily)
            assertEquals(tokens.title.fontFamily, typography.titleLarge.fontFamily)
            assertEquals(tokens.body.fontFamily, typography.bodyLarge.fontFamily)
            assertEquals(tokens.button.fontFamily, typography.labelLarge.fontFamily)
            assertEquals(Color.Unspecified, typography.bodyLarge.color)
            assertEquals(tokens.body.fontSize, typography.bodyLarge.fontSize)
        }

    @Test
    fun `stock Material 3 keeps its native ripple indication`() =
        runComposeUiTest {
            var indication: Indication? = null
            setContent {
                DodoTheme {
                    indication = LocalIndication.current
                }
            }
            waitForIdle()
            assertNotEquals(DodoFocusIndication.inset()::class, indication!!::class)
        }

    @Test
    fun `content outside a surface is light, so state layers and ripples brighten instead of darken`() =
        runComposeUiTest {
            var contentColor = Color.Unspecified
            setContent { DodoTheme { contentColor = LocalContentColor.current } }
            waitForIdle()
            assertEquals(DodoColors.Emerald.onSurface, contentColor)
        }
}
