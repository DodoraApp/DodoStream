package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.outfit_bold
import app.dodora.dodostream.core.designsystem.resources.outfit_regular
import app.dodora.dodostream.core.designsystem.resources.outfit_semibold
import app.dodora.dodostream.core.designsystem.resources.poppins_bold
import app.dodora.dodostream.core.designsystem.resources.poppins_regular
import app.dodora.dodostream.core.designsystem.resources.poppins_semibold
import org.jetbrains.compose.resources.Font

/** Native text styles: Outfit for display/headings/buttons, Poppins for body and labels. */
@Immutable
data class DodoTypography(
    val display: TextStyle,
    val headline: TextStyle,
    val title: TextStyle,
    val subtitle: TextStyle,
    val body: TextStyle,
    val bodySmall: TextStyle,
    val label: TextStyle,
    val button: TextStyle,
    val pin: TextStyle,
)

@Composable
internal fun rememberDodoTypography(colors: DodoColors): DodoTypography {
    val outfitRegular = Font(Res.font.outfit_regular, FontWeight.Normal)
    val outfitSemiBold = Font(Res.font.outfit_semibold, FontWeight.SemiBold)
    val outfitBold = Font(Res.font.outfit_bold, FontWeight.Bold)
    val poppinsRegular = Font(Res.font.poppins_regular, FontWeight.Normal)
    val poppinsSemiBold = Font(Res.font.poppins_semibold, FontWeight.SemiBold)
    val poppinsBold = Font(Res.font.poppins_bold, FontWeight.Bold)
    return remember(colors, outfitRegular, outfitSemiBold, outfitBold, poppinsRegular, poppinsSemiBold, poppinsBold) {
        val outfit = FontFamily(outfitRegular, outfitSemiBold, outfitBold)
        val poppins = FontFamily(poppinsRegular, poppinsSemiBold, poppinsBold)
        DodoTypography(
            display =
                TextStyle(
                    fontFamily = outfit,
                    fontWeight = FontWeight.Bold,
                    fontSize = 48.sp,
                    lineHeight = 56.sp,
                    color = colors.onSurface,
                ),
            headline =
                TextStyle(
                    fontFamily = outfit,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    lineHeight = 40.sp,
                    color = colors.onSurface,
                ),
            title =
                TextStyle(
                    fontFamily = outfit,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    color = colors.onSurface,
                ),
            subtitle =
                TextStyle(
                    fontFamily = outfit,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    color = colors.onSurface,
                ),
            body =
                TextStyle(
                    fontFamily = poppins,
                    fontWeight = FontWeight.Normal,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    color = colors.onSurface,
                ),
            bodySmall =
                TextStyle(
                    fontFamily = poppins,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.onSurfaceVariant,
                ),
            label =
                TextStyle(
                    fontFamily = poppins,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.4.sp,
                    color = colors.onSurfaceVariant,
                ),
            button =
                TextStyle(
                    fontFamily = outfit,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    color = colors.onSurface,
                ),
            pin =
                TextStyle(
                    fontFamily = outfit,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    lineHeight = 40.sp,
                    letterSpacing = 8.sp,
                    color = colors.onSurface,
                ),
        )
    }
}
