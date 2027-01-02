package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlinx.coroutines.delay

/**
 * Says once, over the picture, what somebody got: [headline] larger, [details] below it. It rises in part by part, stays
 * for a moment and calls [onFinish] after it has faded. Only for fingers. It takes no touch and no screen reader reads it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DodoPlayerStartInfo(
    headline: List<String>,
    details: List<String>,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInputModeManager.current.inputMode != InputMode.Touch) return
    val whole = remember { Animatable(1f) }
    val currentOnFinish by rememberUpdatedState(onFinish)
    LaunchedEffect(Unit) {
        delay(DodoMotion.PLAYER_START_MILLIS)
        whole.animateTo(0f, DodoMotion.long())
        currentOnFinish()
    }
    if (headline.isEmpty() && details.isEmpty()) return
    val scrim = DodoTheme.colors.scrim
    val shadow =
        with(LocalDensity.current) {
            Shadow(scrim, Offset(0f, DodoDimens.player.startShadowDrop.toPx()), DodoDimens.player.startShadow.toPx())
        }
    Column(
        modifier
            .windowInsetsPadding(WindowInsets.displayCutout)
            // Where the title of the controls begins, beside the way back.
            .padding(start = gutter() + DodoDimens.components.buttonHeight + DodoDimens.spacing.l, end = gutter())
            .padding(top = DodoDimens.player.edge)
            .graphicsLayer {
                alpha = whole.value
                // Without a buffer of its own, which would cut off the shadow.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }.testTag("player-start-info"),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
    ) {
        val title = DodoTheme.typography.title.copy(shadow = shadow)
        val body = DodoTheme.typography.body.copy(shadow = shadow)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
            headline.forEachIndexed { index, part -> RisingText(part, title, index) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
            details.forEachIndexed { index, part -> RisingText(part, body, headline.size + index) }
        }
    }
}

@Composable
private fun RisingText(
    text: String,
    style: TextStyle,
    index: Int,
) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, DodoMotion.rise(index)) }
    DodoText(
        text,
        Modifier
            .graphicsLayer {
                alpha = shown.value
                translationY = (1f - shown.value) * DodoDimens.player.startRise.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }.semantics { hideFromAccessibility() },
        style = style,
        color = DodoTheme.colors.onSurface,
    )
}
