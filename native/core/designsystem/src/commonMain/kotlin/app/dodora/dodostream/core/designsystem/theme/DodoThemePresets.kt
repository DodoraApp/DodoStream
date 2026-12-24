package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.Immutable

/** A named color preset of the native theme. */
@Immutable
data class DodoThemePreset(
    val id: String,
    val colors: DodoColors,
)

/**
 * Native dark theme presets, tuned in the M3 gallery. Each preset owns a complete tonal palette so surfaces,
 * glass, selection and Material 3 roles follow the active preset rather than mixing literal colors.
 */
object DodoThemePresets {
    const val DEFAULT_ID = "emerald"

    val all: List<DodoThemePreset> =
        listOf(
            DodoThemePreset(DEFAULT_ID, DodoColors.Emerald),
            DodoThemePreset("sapphire", DodoColors.Sapphire),
            DodoThemePreset("amethyst", DodoColors.Amethyst),
            DodoThemePreset("ember", DodoColors.Ember),
        )

    private val byId = all.associateBy(DodoThemePreset::id)

    /** The preset with [id]; an unknown or retired ID falls back to the default preset. */
    fun byId(id: String): DodoThemePreset = byId[id] ?: all.first()
}
