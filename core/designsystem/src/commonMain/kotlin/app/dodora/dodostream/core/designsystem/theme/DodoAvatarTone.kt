package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The colors a profile can have. They belong to the person, so they stay the same in every theme. */
@Immutable
enum class DodoAvatarTone(
    val container: Color,
    val content: Color,
) {
    Green(Color(0xFF11502D), Color(0xFFB4F5C8)),
    Teal(Color(0xFF0D5257), Color(0xFFB5F0F2)),
    Blue(Color(0xFF104A7D), Color(0xFFCBE3FF)),
    Indigo(Color(0xFF3B3F94), Color(0xFFDEE0FF)),
    Violet(Color(0xFF522B8E), Color(0xFFEDDCFF)),
    Pink(Color(0xFF7A2A5C), Color(0xFFFFD8EB)),
    Red(Color(0xFF86272C), Color(0xFFFFDAD6)),
    Orange(Color(0xFF733C05), Color(0xFFFFDDC0)),
}
