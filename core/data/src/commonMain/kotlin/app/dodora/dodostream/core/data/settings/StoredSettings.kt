package app.dodora.dodostream.core.data.settings

import app.dodora.dodostream.core.model.download.AfterWatching
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.settings.SubtitleBackgroundColor
import app.dodora.dodostream.core.model.settings.SubtitleFont
import app.dodora.dodostream.core.model.settings.SubtitlePosition
import app.dodora.dodostream.core.model.settings.SubtitlePreset
import app.dodora.dodostream.core.model.settings.SubtitleSize
import app.dodora.dodostream.core.model.settings.SubtitleStyle
import app.dodora.dodostream.core.model.settings.SubtitleTextColor
import app.dodora.dodostream.core.model.settings.selectableLanguage

/**
 * Settings as named texts. A value that is the default is null and gets no row, so a better default later reaches everybody
 * who never chose. A text this version does not know reads as the default, and only for that one value.
 */
internal typealias StoredSettings = Map<String, String?>

private const val OFF = "off"

internal fun PlaybackSettings.toStored(): StoredSettings =
    mapOf(
        "starts_first_stream" to startsFirstStream.stored(),
        "asks_introdb" to asksIntroDb.stored(),
        "audio_languages" to audioLanguages.stored(),
        "subtitle_languages" to if (subtitleLanguages == null) OFF else subtitleLanguages.orEmpty().stored(),
    )

internal fun StoredSettings.toPlaybackSettings() =
    PlaybackSettings(
        startsFirstStream = this["starts_first_stream"].toSwitch(),
        asksIntroDb = this["asks_introdb"].toSwitch(),
        audioLanguages = languages("audio_languages"),
        subtitleLanguages = if (this["subtitle_languages"] == OFF) null else languages("subtitle_languages"),
    )

internal fun SubtitleStyle.toStored(): StoredSettings {
    val plain = SubtitleStyle(preset)
    return mapOf(
        "subtitle_preset" to preset.key.takeIf { preset != SubtitleStyle().preset },
        "subtitle_size" to size.key.takeIf { size != plain.size },
        "subtitle_position" to position.key.takeIf { position != plain.position },
        "subtitle_font" to font.key.takeIf { font != plain.font },
        "subtitle_text_color" to textColor.key.takeIf { textColor != plain.textColor },
        "subtitle_text_opacity" to textOpacity.toString().takeIf { textOpacity != plain.textOpacity },
        "subtitle_background_color" to backgroundColor.key.takeIf { backgroundColor != plain.backgroundColor },
        "subtitle_background_opacity" to backgroundOpacity.toString().takeIf { backgroundOpacity != plain.backgroundOpacity },
    )
}

internal fun StoredSettings.toSubtitleStyle(): SubtitleStyle {
    val plain = SubtitleStyle(choice("subtitle_preset", SubtitlePreset.entries) { it.key } ?: SubtitleStyle().preset)
    return plain.copy(
        size = choice("subtitle_size", SubtitleSize.entries) { it.key } ?: plain.size,
        position = choice("subtitle_position", SubtitlePosition.entries) { it.key } ?: plain.position,
        font = choice("subtitle_font", SubtitleFont.entries) { it.key } ?: plain.font,
        textColor = choice("subtitle_text_color", SubtitleTextColor.entries) { it.key } ?: plain.textColor,
        textOpacity = percent("subtitle_text_opacity", SubtitleStyle.TextOpacities) ?: plain.textOpacity,
        backgroundColor = choice("subtitle_background_color", SubtitleBackgroundColor.entries) { it.key } ?: plain.backgroundColor,
        backgroundOpacity = percent("subtitle_background_opacity", SubtitleStyle.BackgroundOpacities) ?: plain.backgroundOpacity,
    )
}

internal fun AfterWatching.toStored(): StoredSettings = mapOf("after_watching" to key.takeIf { this != AfterWatching.Ask })

internal fun StoredSettings.toAfterWatching(): AfterWatching =
    choice("after_watching", AfterWatching.entries) { it.key } ?: AfterWatching.Ask

/** For a switch that is off by default. */
internal fun Boolean.stored(): String? = if (this) true.toString() else null

internal fun String?.toSwitch(): Boolean = this == true.toString()

private fun List<String>.stored(): String? = joinToString(",").ifEmpty { null }

private fun StoredSettings.languages(name: String): List<String> =
    this[name]
        .orEmpty()
        .split(',')
        .mapNotNull(::selectableLanguage)
        .distinct()

private fun <T> StoredSettings.choice(
    name: String,
    options: List<T>,
    key: (T) -> String,
): T? = options.firstOrNull { key(it) == this[name] }

private fun StoredSettings.percent(
    name: String,
    range: IntRange,
): Int? = this[name]?.toIntOrNull()?.takeIf { it in range }
