package app.dodora.dodostream.core.model.settings

enum class SubtitleFont(
    /** The text in the database. */
    val key: String,
) {
    Standard("standard"),
    Serif("serif"),
    Typewriter("typewriter"),
}

/** The colors of the text. The design system decides how each one looks. */
enum class SubtitleTextColor(
    /** The text in the database. */
    val key: String,
) {
    White("white"),
    Cream("cream"),
    Yellow("yellow"),
    Cyan("cyan"),
}

/** The colors behind the text. All are dark, so every text color can be read on them. */
enum class SubtitleBackgroundColor(
    /** The text in the database. */
    val key: String,
) {
    Black("black"),
    Gray("gray"),
    Blue("blue"),
}

/** The height of the text as a share of the height of the video. */
enum class SubtitleSize(
    /** The text in the database. */
    val key: String,
    val share: Float,
) {
    Small("small", 0.04f),
    Medium("medium", 0.05f),
    Large("large", 0.065f),
    Huge("huge", 0.085f),
}

/** The distance from the lower edge as a share of the height of the video. */
enum class SubtitlePosition(
    /** The text in the database. */
    val key: String,
    val share: Float,
) {
    Low("low", 0.03f),
    Normal("normal", 0.07f),
    High("high", 0.16f),
}

/** A complete look in one press. Size and position are a matter of the screen and stay as they are. */
enum class SubtitlePreset(
    /** The text in the database. */
    val key: String,
    val font: SubtitleFont = SubtitleFont.Standard,
    val textColor: SubtitleTextColor = SubtitleTextColor.White,
    val backgroundOpacity: Int = 0,
) {
    Classic("classic"),
    Box("box", backgroundOpacity = 75),
    Yellow("yellow", textColor = SubtitleTextColor.Yellow),
    Cinema("cinema", font = SubtitleFont.Serif, textColor = SubtitleTextColor.Cream),
}

/** How subtitles look. Whatever is not given comes from the [preset]. Opacities are percentages. */
data class SubtitleStyle(
    val preset: SubtitlePreset = SubtitlePreset.Classic,
    val size: SubtitleSize = SubtitleSize.Medium,
    val position: SubtitlePosition = SubtitlePosition.Normal,
    val font: SubtitleFont = preset.font,
    val textColor: SubtitleTextColor = preset.textColor,
    val textOpacity: Int = OPAQUE,
    val backgroundColor: SubtitleBackgroundColor = SubtitleBackgroundColor.Black,
    val backgroundOpacity: Int = preset.backgroundOpacity,
) {
    /** Whether something else than size and position differs from the [preset]. */
    val isAdjusted: Boolean get() = this != with(preset)

    /** The look of [preset], without any adjustment of the last one. */
    fun with(preset: SubtitlePreset): SubtitleStyle = SubtitleStyle(preset, size, position)

    companion object {
        const val OPAQUE = 100

        /** Text that is fainter than this cannot be read. */
        val TextOpacities = 40..OPAQUE
        val BackgroundOpacities = 0..OPAQUE
    }
}
