package app.dodora.dodostream.shared.feature.settings

import androidx.compose.ui.graphics.Color
import app.dodora.dodostream.core.designsystem.theme.DodoSubtitleColors
import app.dodora.dodostream.core.designsystem.theme.DodoSubtitleFont
import app.dodora.dodostream.core.designsystem.theme.DodoSubtitleStyle
import app.dodora.dodostream.core.model.settings.SubtitleBackgroundColor
import app.dodora.dodostream.core.model.settings.SubtitleFont
import app.dodora.dodostream.core.model.settings.SubtitleStyle
import app.dodora.dodostream.core.model.settings.SubtitleTextColor

/** The chosen style as the design system draws it, for the preview and for the player. */
internal val SubtitleStyle.look: DodoSubtitleStyle
    get() =
        DodoSubtitleStyle(
            textHeight = size.share,
            bottom = position.share,
            font = font.look,
            textColor = textColor.look,
            textOpacity = textOpacity / PERCENT,
            backgroundColor = backgroundColor.look,
            backgroundOpacity = backgroundOpacity / PERCENT,
        )

private val SubtitleFont.look: DodoSubtitleFont
    get() =
        when (this) {
            SubtitleFont.Standard -> DodoSubtitleFont.Standard
            SubtitleFont.Serif -> DodoSubtitleFont.Serif
            SubtitleFont.Typewriter -> DodoSubtitleFont.Typewriter
        }

private val SubtitleTextColor.look: Color
    get() =
        when (this) {
            SubtitleTextColor.White -> DodoSubtitleColors.white
            SubtitleTextColor.Cream -> DodoSubtitleColors.cream
            SubtitleTextColor.Yellow -> DodoSubtitleColors.yellow
            SubtitleTextColor.Cyan -> DodoSubtitleColors.cyan
        }

private val SubtitleBackgroundColor.look: Color
    get() =
        when (this) {
            SubtitleBackgroundColor.Black -> DodoSubtitleColors.black
            SubtitleBackgroundColor.Gray -> DodoSubtitleColors.gray
            SubtitleBackgroundColor.Blue -> DodoSubtitleColors.blue
        }

private const val PERCENT = 100f
