package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.test.Test
import kotlin.test.assertEquals

class DodoScrimTest {
    @Test
    fun `scrims hand artwork off to the active preset background`() {
        DodoThemePresets.all.forEach { preset ->
            val colors = preset.colors
            assertEquals(0f, DodoScrim.verticalTopColor(colors).alpha, ALPHA_TOLERANCE)
            assertEquals(DodoScrim.MIDDLE_ALPHA, DodoScrim.verticalMiddleColor(colors).alpha, ALPHA_TOLERANCE)
            assertEquals(1f, DodoScrim.verticalBottomColor(colors).alpha, ALPHA_TOLERANCE)
            assertEquals(colors.background.rgb(), DodoScrim.verticalBottomColor(colors).rgb(), preset.id)
            assertEquals(colors.background.rgb(), DodoScrim.horizontalStartColor(colors).rgb(), preset.id)
            assertEquals(DodoScrim.HORIZONTAL_STRONG_ALPHA, DodoScrim.horizontalStartColor(colors).alpha, ALPHA_TOLERANCE)
            assertEquals(0f, DodoScrim.horizontalEndColor(colors).alpha, ALPHA_TOLERANCE)
        }
    }

    private fun Color.rgb(): Int = toArgb() and 0x00FFFFFF

    private companion object {
        /** Compose stores sRGB alpha in 8 bits, so alphas round to the nearest 1/255. */
        const val ALPHA_TOLERANCE = 0.005f
    }
}
