package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.window.core.layout.WindowSizeClass

/** Width classes using the Material 3 window breakpoints. */
enum class DodoWidthSizeClass {
    Compact,
    Medium,
    Expanded,
}

/** Height classes using the Material 3 window breakpoints. */
enum class DodoHeightSizeClass {
    Compact,
    Medium,
    Expanded,
}

/**
 * DodoStream's layout decisions from the Material 3 adaptive window size class. Layout adapts to the window,
 * never to a device-class flag; the same rules serve TV, tablet, phone and resizable windows.
 */
@Immutable
data class DodoWindowSizeClass(
    val width: DodoWidthSizeClass,
    val height: DodoHeightSizeClass,
) {
    /** The floating rail is used on wide, tall-enough windows (TV and tablet landscape); everything else uses the tab bar. */
    val usesNavRail: Boolean get() = width == DodoWidthSizeClass.Expanded && height != DodoHeightSizeClass.Compact

    val usesTabBar: Boolean get() = !usesNavRail

    /** Compact/medium widths and short-height phone landscape get the Nav3 slide; wide, taller layouts fade only. */
    val usesSlideTransitions: Boolean get() = width != DodoWidthSizeClass.Expanded || height == DodoHeightSizeClass.Compact

    /** Modals use a bottom sheet on compact widths or short-height phone landscape, and dialogs otherwise. */
    val usesDialogs: Boolean get() = width != DodoWidthSizeClass.Compact && height != DodoHeightSizeClass.Compact

    /** A panel sits beside its origin on wide windows, also on a phone in landscape, where a sheet would be too low. */
    val usesSidePanel: Boolean get() = width == DodoWidthSizeClass.Expanded

    /** Phones, in either orientation, get the smaller card sizes. */
    val usesCompactCards: Boolean get() = width == DodoWidthSizeClass.Compact || height == DodoHeightSizeClass.Compact

    /** The horizontal page margin that titles, controls and the first card of a rail line up on. */
    val pageGutter: Dp get() = if (width == DodoWidthSizeClass.Compact) DodoDimens.spacing.m else DodoDimens.spacing.l

    companion object {
        private val CompactDefault = DodoWindowSizeClass(DodoWidthSizeClass.Compact, DodoHeightSizeClass.Compact)

        internal fun default(): DodoWindowSizeClass = CompactDefault

        /** Maps the official Material 3 adaptive [WindowSizeClass] into Dodo layout buckets. */
        fun from(sizeClass: WindowSizeClass): DodoWindowSizeClass {
            val width =
                when {
                    sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> {
                        DodoWidthSizeClass.Expanded
                    }

                    sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> {
                        DodoWidthSizeClass.Medium
                    }

                    else -> {
                        DodoWidthSizeClass.Compact
                    }
                }
            val height =
                when {
                    sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_EXPANDED_LOWER_BOUND) -> {
                        DodoHeightSizeClass.Expanded
                    }

                    sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND) -> {
                        DodoHeightSizeClass.Medium
                    }

                    else -> {
                        DodoHeightSizeClass.Compact
                    }
                }
            return DodoWindowSizeClass(width = width, height = height)
        }

        /** Builds a size class from window dimensions in dp; primarily useful for tests and previews. */
        fun fromDp(
            width: Dp,
            height: Dp,
        ): DodoWindowSizeClass = from(WindowSizeClass(widthDp = width.value, heightDp = height.value))
    }
}

@Composable
internal fun rememberDodoWindowSizeClass(): DodoWindowSizeClass {
    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    return remember(adaptiveInfo.windowSizeClass) { DodoWindowSizeClass.from(adaptiveInfo.windowSizeClass) }
}
