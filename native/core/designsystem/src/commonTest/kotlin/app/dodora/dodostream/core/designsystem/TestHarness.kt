package app.dodora.dodostream.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoThemePresets
import app.dodora.dodostream.core.designsystem.theme.DodoWindowSizeClass

/** Representative windows: a 1080p TV at 2x density, a landscape tablet and a portrait phone. */
internal object TestWindows {
    val Tv = DodoWindowSizeClass.fromDp(width = 960.dp, height = 540.dp)
    val TabletLandscape = DodoWindowSizeClass.fromDp(width = 1280.dp, height = 800.dp)
    val TabletPortrait = DodoWindowSizeClass.fromDp(width = 800.dp, height = 1280.dp)
    val Phone = DodoWindowSizeClass.fromDp(width = 412.dp, height = 892.dp)
}

/** Sets [content] inside the Dodo theme on the canvas colour, with an explicit window class. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setDodoContent(
    windowSize: DodoWindowSizeClass = TestWindows.Tv,
    presetId: String = DodoThemePresets.DEFAULT_ID,
    content: @Composable () -> Unit,
) {
    setContent {
        DodoTheme(presetId = presetId, windowSizeClass = windowSize) {
            Box(Modifier.background(DodoTheme.colors.background)) { content() }
        }
    }
}
